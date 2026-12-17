package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.framework.Digests;
import com.moonligh.consult.framework.PageResponse;
import com.moonligh.contract.api.enums.*;
import com.moonligh.contract.api.export.CreateExportRequest;
import com.moonligh.contract.api.export.ExportCreated;
import com.moonligh.contract.api.export.ExportDetail;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.playbook.PlaybookDetail;
import com.moonligh.contract.api.revision.*;
import com.moonligh.contract.api.review.*;
import com.moonligh.contract.api.signoff.CreateSignOffRequest;
import com.moonligh.contract.api.signoff.SignOffResult;
import com.moonligh.contract.store.ContractRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 审查主链路：创建、判定、修订、签核与导出。 */
@Service
public class ReviewService {
    private final ContractRepository store;
    private final PlaybookService playbooks;
    @SuppressWarnings("unused")
    private final ObjectMapper mapper;
    private final ClauseVerifier verifier;
    private final ReviewJobPublisher publisher;
    private final boolean inline;
    private final WordingSource wording;
    /** 构建号。空字符串保持为空。 */
    private final String applicationBuild;

    public ReviewService(ContractRepository store, PlaybookService playbooks, ObjectMapper mapper) {
        this(store, playbooks, mapper, "phase1");
    }

    /** 测试指定构建号。传入空字符串时快照保持空。 */
    ReviewService(ContractRepository store, PlaybookService playbooks, ObjectMapper mapper, String applicationBuild) {
        this(store, playbooks, mapper, ExampleQuestionVerifier::verify,
                new ReviewJobPublisher(store, (ReviewJobPublisher.StageSender) null), null, applicationBuild);
    }

    /**
     * 生产构造。检索走注入的模型核验，主模型失败不会抛出本服务。
     * 有队列发送器时创建审查只写入 Outbox，由投递程序发送。
     *
     * @param store 存储
     * @param playbooks 规则包
     * @param mapper 序列化
     * @param publisher 投递程序
     * @param verifier 模型核验。DeepSeek 失败后再试一次，仍失败改走通义
     * @param applicationBuild 构建号。空着就写入空字符串
     */
    @Autowired
    public ReviewService(ContractRepository store, PlaybookService playbooks, ObjectMapper mapper,
                         ReviewJobPublisher publisher, ClauseVerifier verifier,
                         @Value("${contract.application-build:}") String applicationBuild) {
        this(store, playbooks, mapper, verifier, publisher, null, applicationBuild);
    }

    /** 用指定核验器判定。示例测试传入本地核验。 */
    ReviewService(ContractRepository store, PlaybookService playbooks, ObjectMapper mapper, ClauseVerifier verifier) {
        this(store, playbooks, mapper, verifier, new ReviewJobPublisher(store, (ReviewJobPublisher.StageSender) null), null, "phase1");
    }

    /** 测试注入录好的措辞改写。生产构造不传，修订保持模板。 */
    ReviewService(ContractRepository store, PlaybookService playbooks, ObjectMapper mapper, WordingSource wording) {
        this(store, playbooks, mapper, ExampleQuestionVerifier::verify,
                new ReviewJobPublisher(store, (ReviewJobPublisher.StageSender) null), wording, "phase1");
    }

    private ReviewService(ContractRepository store, PlaybookService playbooks, ObjectMapper mapper,
                          ClauseVerifier verifier, ReviewJobPublisher publisher, WordingSource wording,
                          String applicationBuild) {
        this.store = store;
        this.playbooks = playbooks;
        this.mapper = mapper;
        this.verifier = verifier;
        this.publisher = publisher;
        this.inline = !publisher.usesQueue();
        this.wording = wording;
        // 空配置保持空，不替换成 phase1。
        this.applicationBuild = applicationBuild == null ? "" : applicationBuild;
        publisher.bind(this::applyJob);
    }

    /** create。 */

    public ReviewAccepted create(CreateReviewRequest request, String accountId) {
        MatterDetail matter = store.findMatter(request.getMatterId());
        if (matter == null || !accountId.equals(matter.getCreatedBy())) {
            throw new BusinessException(ErrorCode.CONTRACT_MATTER_NOT_FOUND);
        }
        ContractRepository.StoredDocument document = store.findDocument(request.getDocumentId());
        if (document == null) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_NOT_FOUND);
        }
        if (document.upload().getMatterId().longValue() != request.getMatterId()
                || document.upload().getParseStatus() != ParseStatus.READY) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_STATE_CONFLICT);
        }
        boolean alreadySigned = store.findReviews().stream()
                .anyMatch(r -> r.getDocumentId().equals(request.getDocumentId())
                        && r.getStage() == ReviewStage.SIGNED);
        if (alreadySigned) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_STATE_CONFLICT);
        }
        PlaybookDetail playbook = playbooks.publishedFor(request.getPlaybookCode(),
                request.getPlaybookVersion(), matter.getContractType(), matter.getStance(),
                matter.getPosture());

        long reviewId = store.nextId();
        Instant now = Instant.now();
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(reviewId);
        review.setMatterId(request.getMatterId());
        review.setDocumentId(request.getDocumentId());
        review.setStage(ReviewStage.INGESTED);
        review.setComplete(false);
        review.setCreatedAt(now);
        review.setUpdatedAt(now);
        PlaybookReference reference = new PlaybookReference();
        reference.setId(playbook.getId());
        reference.setPlaybookCode(playbook.getPlaybookCode());
        reference.setVersion(playbook.getVersion());
        reference.setContentSha256(playbook.getContentSha256());
        review.setPlaybook(reference);
        store.saveReview(review);

        review.setStage(ReviewStage.EXTRACTED);
        review.setComplete(false);
        review.setUpdatedAt(Instant.now());
        store.saveReview(review);
        dispatch(review, ReviewStage.JUDGED, document.detail().getContentSha256());
        review = store.findReview(reviewId);

        ReviewAccepted accepted = new ReviewAccepted();
        accepted.setReviewId(reviewId);
        accepted.setStage(review.getStage());
        accepted.setComplete(review.isComplete());
        accepted.setRetryAfterMs(inline ? 0L : 1000L);
        accepted.setCreatedAt(now);
        return accepted;
    }

    /**
     * 模型超时或格式无法核验之后，按同一文档再判定。已签核的审查不能重跑。
     */
    ReviewAccepted retry(long reviewId, String accountId) {
        ReviewDetail review = get(reviewId, accountId);
        if (review.getStage() != ReviewStage.FAILED) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_STATE_CONFLICT);
        }
        ContractRepository.StoredDocument document = store.findDocument(review.getDocumentId());
        if (document == null) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_NOT_FOUND);
        }
        publisher.requeue(jobKey(reviewId, ReviewStage.JUDGED, document.detail().getContentSha256()));
        dispatch(review, ReviewStage.JUDGED, document.detail().getContentSha256());
        review = store.findReview(reviewId);
        ReviewAccepted accepted = new ReviewAccepted();
        accepted.setReviewId(reviewId);
        accepted.setStage(review.getStage());
        accepted.setComplete(review.isComplete());
        accepted.setRetryAfterMs(inline ? 0L : 1000L);
        return accepted;
    }

    /** 模型没有可用结果。切分和单元格保留，审查记为失败。 */
    private static ReviewFailure modelUnavailable() {
        ReviewFailure failure = new ReviewFailure();
        failure.setInternalReasonCode("MODEL_UNAVAILABLE");
        failure.setMessage("模型超时或格式无法核验");
        failure.setFailedStage(ReviewStage.JUDGED);
        return failure;
    }

    /** get。 */

    public ReviewDetail get(long reviewId, String accountId) {
        ReviewDetail review = store.findReview(reviewId);
        if (review == null) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_NOT_FOUND);
        }
        requireMatterReader(review.getMatterId(), accountId);
        return review;
    }

    /** checks。 */

    public PageResponse<CheckSummary> checks(long reviewId, String accountId, int page, int size) {
        get(reviewId, accountId);
        List<CheckSummary> values = store.findChecks(reviewId).stream()
                .sorted(Comparator.comparing(CheckSummary::getCheckExecutionId)).toList();
        return page(values, page, size);
    }

    /** coverage。 */

    public PageResponse<CoverageItem> coverage(long reviewId, String accountId,
                                                Long executionId, String checkCode,
                                                int page, int size) {
        get(reviewId, accountId);
        List<CoverageItem> values = store.findCoverage(reviewId).stream()
                .filter(c -> executionId == null || executionId.equals(c.getCheckExecutionId()))
                .filter(c -> checkCode == null || checkCode.equals(c.getCheckCode()))
                .sorted(Comparator.comparing(CoverageItem::getClauseId)).toList();
        return page(values, page, size);
    }

    /** findings。 */

    public PageResponse<FindingItem> findings(long reviewId, String accountId,
                                               CheckStatus status, Boolean redLine,
                                               int page, int size) {
        get(reviewId, accountId);
        List<FindingItem> values = store.findFindings(reviewId).stream()
                .filter(f -> status == null || status == f.getStatus())
                .filter(f -> redLine == null || redLine == f.isRedLine())
                .sorted(Comparator.comparing(FindingItem::getFindingId)).toList();
        return page(values, page, size);
    }

    /** createRevisions。 */

    public RevisionsAccepted createRevisions(CreateRevisionsRequest request,
                                                           String accountId) {
        ReviewDetail review = get(request.getReviewId(), accountId);
        requireMatterOwner(review.getMatterId(), accountId);
        if (review.getStage() != ReviewStage.JUDGED) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_STATE_CONFLICT);
        }
        PlaybookDetail playbook = playbooks.get(review.getPlaybook().getPlaybookCode(),
                review.getPlaybook().getVersion());
        java.util.Map<String, CheckDefinitionDto> rules = new java.util.HashMap<>();
        for (CheckDefinitionDto rule : playbook.getRules()) {
            rules.put(rule.getCheckCode(), rule);
        }
        List<FindingItem> selected = store.findFindings(review.getReviewId()).stream()
                .filter(f -> f.getStatus() == CheckStatus.RISK
                        || f.getStatus() == CheckStatus.NOT_FOUND
                        || f.getStatus() == CheckStatus.INSUFFICIENT_EVIDENCE)
                .filter(f -> f.getAction() != FindingAction.REPORT_ONLY)
                .filter(f -> request.getFindingIds() == null || request.getFindingIds().isEmpty()
                        || request.getFindingIds().contains(f.getFindingId()))
                .sorted(Comparator.comparing(FindingItem::getFindingId)).toList();
        List<RevisionItem> drafted = new ArrayList<>();
        for (FindingItem finding : selected) {
            CheckDefinitionDto rule = rules.get(finding.getCheckCode());
            RevisionItem item = new RevisionItem();
            item.setRevisionId(store.nextId());
            item.setFindingId(finding.getFindingId());
            item.setDrafter(Drafter.TEMPLATE);
            item.setNewText(rule == null || rule.getPreferredText() == null ? "" : rule.getPreferredText());
            // 有录好的改写时，只在模板结果上替换。没配置就保持模板。
            if (wording != null) {
                WordingDrafter.Draft draft = WordingDrafter.draft(item.getNewText(), wording.rewrite(item.getNewText()));
                item.setNewText(draft.text());
                item.setDrafter(draft.drafter());
                item.getFlags().addAll(draft.flags());
            }
            // 首选文案里还留着槽位时，标出待填，不假装已经填完。
            if (item.getNewText().contains("{") && item.getNewText().contains("}")) {
                item.getFlags().add(RevisionFlag.SLOT_UNFILLED);
            }
            item.setAlternateText(rule == null ? null : rule.getFallbackText());
            RevisionTargetDto target = new RevisionTargetDto();
            if (finding.getAction() == FindingAction.INSERT && finding.getClauseId() == null) {
                item.setAction(RevisionAction.INSERT);
                target.setType(RevisionTargetType.INSERTION_POINT);
                target.setAnchorType(InsertionAnchorType.DOCUMENT_END);
                target.setOriginalText("");
                item.getFlags().add(RevisionFlag.PLACEMENT_REVIEW_REQUIRED);
            } else if (finding.getClauseId() == null) {
                item.setAction(RevisionAction.COMMENT);
                target.setType(RevisionTargetType.DOCUMENT);
                target.setOriginalText("");
            } else {
                ContractRepository.Clause clause = store.findClause(finding.getClauseId());
                item.setAction(switch (finding.getAction()) {
                    case INSERT -> RevisionAction.INSERT;
                    case DELETE -> RevisionAction.DELETE;
                    case COMMENT -> RevisionAction.COMMENT;
                    default -> RevisionAction.REPLACE;
                });
                if (finding.getAction() == FindingAction.INSERT) {
                    target.setType(RevisionTargetType.INSERTION_POINT);
                    target.setAnchorType(InsertionAnchorType.CLAUSE_AFTER);
                    target.setClauseId(clause.id());
                    target.setCharOffset(clause.end());
                    target.setOriginalText("");
                } else {
                    target.setType(RevisionTargetType.RANGE);
                    target.setClauseId(clause.id());
                    target.setCharStart(clause.start());
                    target.setCharEnd(clause.end());
                    target.setOriginalText(clause.text());
                }
            }
            item.setTarget(target);
            drafted.add(item);
        }
        // 两个非批注修订的区间重叠时标出，签核不能自动通过。
        markOverlaps(drafted);
        for (RevisionItem item : drafted) {
            store.saveRevision(review.getReviewId(), item);
        }
        review.setReviewPackageSha256(reviewPackageHash(review));
        review.setStage(ReviewStage.REVISED);
        review.setUpdatedAt(Instant.now());
        store.saveReview(review);
        recordStep(review, ReviewStage.REVISED, review.getReviewPackageSha256(),
                Digests.sha256Hex(String.valueOf(drafted.size())));
        dispatch(review, ReviewStage.REVISED, review.getReviewPackageSha256());

        RevisionsAccepted accepted = new RevisionsAccepted();
        accepted.setReviewId(review.getReviewId());
        accepted.setStage(review.getStage());
        accepted.setRevisionStatus(3);
        accepted.setRetryAfterMs(0L);
        return accepted;
    }

    /** revisions。 */

    public RevisionListResponse revisions(long reviewId, String accountId) {
        ReviewDetail review = get(reviewId, accountId);
        RevisionListResponse response = new RevisionListResponse();
        response.setReviewId(reviewId);
        response.setStage(review.getStage());
        response.setReviewPackageSha256(review.getReviewPackageSha256());
        response.setItems(store.findRevisions(reviewId).stream()
                .sorted(Comparator.comparing(RevisionItem::getRevisionId)).toList());
        return response;
    }

    /** signOff。 */

    public SignOffResult signOff(CreateSignOffRequest request, String accountId) {
        ReviewDetail review = get(request.getReviewId(), accountId);
        requireMatterOwner(review.getMatterId(), accountId);
        if (review.getStage() != ReviewStage.REVISED) {
            throw new BusinessException(ErrorCode.CONTRACT_SIGN_OFF_CONFLICT);
        }
        String serverHash = reviewPackageHash(review);
        if (!serverHash.equals(request.getReviewPackageSha256())) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_PACKAGE_CONFLICT);
        }
        if (request.getDecision() == SignOffDecision.APPROVE && hasOverlap(review.getReviewId())) {
            throw new BusinessException(ErrorCode.CONTRACT_SIGN_OFF_CONFLICT);
        }
        if (request.getDecision() == SignOffDecision.APPROVE && review.isRedLineOpen()) {
            if (!request.isAcknowledgeRedLines()
                    || request.getComment() == null || request.getComment().trim().length() < 10) {
                throw new BusinessException(ErrorCode.CONTRACT_RED_LINE_ACK_REQUIRED);
            }
        }
        SignOffResult result = new SignOffResult();
        result.setSignOffId(store.nextId());
        result.setReviewId(review.getReviewId());
        result.setOutcome(request.getDecision() == SignOffDecision.RETURN
                ? SignOffOutcome.RETURNED
                : review.isRedLineOpen()
                ? SignOffOutcome.APPROVED_WITH_ACKNOWLEDGED_RED_LINES : SignOffOutcome.APPROVED);
        result.setReviewPackageSha256(review.getReviewPackageSha256());
        result.setSignedAt(Instant.now());
        store.saveSignoff(accountId, result);
        review.setStage(request.getDecision() == SignOffDecision.RETURN
                ? ReviewStage.JUDGED : ReviewStage.SIGNED);
        review.setUpdatedAt(result.getSignedAt());
        store.saveReview(review);
        if (review.getStage() == ReviewStage.SIGNED) {
            recordStep(review, ReviewStage.SIGNED, review.getReviewPackageSha256(),
                    Digests.sha256Hex(String.valueOf(result.getSignOffId())));
        }
        return result;
    }

    /** createExport。 */

    public ExportCreated createExport(CreateExportRequest request, String accountId) {
        ReviewDetail review = get(request.getReviewId(), accountId);
        requireMatterOwner(review.getMatterId(), accountId);
        if (review.getStage() != ReviewStage.SIGNED) {
            throw new BusinessException(ErrorCode.CONTRACT_EXPORT_NOT_READY);
        }
        // 导出前按当前条款重读原文，对不上就拒绝。
        if (!originalsStillMatch(review.getReviewId())) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_PACKAGE_CONFLICT);
        }
        // 签核后重算完整审查包，和签核时保存的哈希不一致就拒绝。
        if (!reviewPackageHash(review).equals(review.getReviewPackageSha256())) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_PACKAGE_CONFLICT);
        }
        long id = store.nextId();
        Instant now = Instant.now();
        String content = exportContent(request.getType(), review);
        ExportDetail<String> detail = new ExportDetail<>();
        detail.setExportId(id);
        detail.setReviewId(review.getReviewId());
        detail.setType(request.getType());
        detail.setContentSha256(Digests.sha256Hex(content));
        detail.setContent(content);
        detail.setCreatedAt(now);
        store.saveExport(detail);
        ExportCreated created = new ExportCreated();
        created.setExportId(id);
        created.setReviewId(review.getReviewId());
        created.setType(request.getType());
        created.setContentSha256(detail.getContentSha256());
        created.setLocation("/api/contract-review/exports?exportId=" + id);
        created.setCreatedAt(now);
        return created;
    }

    /** export。 */

    public ExportDetail<?> export(long exportId, String accountId) {
        ExportDetail<?> detail = store.findExport(exportId);
        if (detail == null) {
            throw new BusinessException(ErrorCode.CONTRACT_EXPORT_NOT_FOUND);
        }
        ReviewDetail review = get(detail.getReviewId(), accountId);
        requireMatterOwner(review.getMatterId(), accountId);
        return detail;
    }

    /** 完整审查包哈希。阶段和时间不参与。 */
    private String reviewPackageHash(ReviewDetail review) {
        return ReviewPackageHash.of(mapper, review, store.findDocument(review.getDocumentId()),
                store.findChecks(review.getReviewId()), store.findCoverage(review.getReviewId()),
                store.findFindings(review.getReviewId()), store.findRevisions(review.getReviewId()));
    }

    private void requireMatterReader(long matterId, String accountId) {
        if (!MatterAccess.canRead(store, matterId, accountId)) {
            throw new BusinessException(ErrorCode.CONTRACT_MATTER_NOT_FOUND);
        }
    }

    private void requireMatterOwner(long matterId, String accountId) {
        // 修订、签核和导出仍只允许创建人。
        if (!MatterAccess.canWrite(store, matterId, accountId)) {
            throw new BusinessException(ErrorCode.CONTRACT_MATTER_NOT_FOUND);
        }
    }

    private boolean runChecks(ReviewDetail review, ContractRepository.StoredDocument document) {
        PlaybookDetail playbook = playbooks.get(review.getPlaybook().getPlaybookCode(),
                review.getPlaybook().getVersion());
        java.util.Map<String, CheckDefinitionDto> byCode = new java.util.HashMap<>();
        for (CheckDefinitionDto rule : playbook.getRules()) {
            byCode.put(rule.getCheckCode(), rule);
        }
        List<CheckDefinitionDto> ordered = new ArrayList<>();
        for (var reference : playbook.getChecks()) {
            CheckDefinitionDto rule = byCode.get(reference.getCheckCode());
            if (rule != null) {
                ordered.add(rule);
            }
        }
        boolean judged = new CheckJudge(store, verifier).run(review, document, ordered);
        ExecutionSnapshotDto snapshot = new ExecutionSnapshotDto();
        snapshot.setApplicationBuild(applicationBuild);
        snapshot.setRuleExecutorVersion("deterministic-1");
        snapshot.setDocxParserVersion("poi-5.4.1");
        snapshot.setSegmenterVersion("heading-1");
        snapshot.setOutputSchemaVersion("1");
        snapshot.setCheckDefinitionSha256(checkDefinitionHash(ordered));
        review.setExecutionSnapshot(snapshot);
        return judged;
    }

    /** 按执行顺序拼接检查项定义，得到可追溯的哈希。 */
    static String checkDefinitionHash(List<CheckDefinitionDto> checks) {
        StringBuilder text = new StringBuilder();
        for (CheckDefinitionDto check : checks) {
            text.append(check.getCheckCode() == null ? "" : check.getCheckCode()).append('\n');
            text.append(check.getVerifyQuestion() == null ? "" : check.getVerifyQuestion()).append('\n');
            text.append(check.getPreferredText() == null ? "" : check.getPreferredText()).append('\n');
        }
        return Digests.sha256Hex(text.toString());
    }

    /** 同一条款上两段非批注修订重叠时打标。 */
    private static void markOverlaps(List<RevisionItem> items) {
        for (int i = 0; i < items.size(); i++) {
            for (int j = i + 1; j < items.size(); j++) {
                if (rangesOverlap(items.get(i), items.get(j))) {
                    addOverlap(items.get(i));
                    addOverlap(items.get(j));
                }
            }
        }
    }

    private static boolean rangesOverlap(RevisionItem left, RevisionItem right) {
        if (left.getAction() == RevisionAction.COMMENT || right.getAction() == RevisionAction.COMMENT) {
            return false;
        }
        RevisionTargetDto a = left.getTarget();
        RevisionTargetDto b = right.getTarget();
        if (a == null || b == null || a.getType() != RevisionTargetType.RANGE || b.getType() != RevisionTargetType.RANGE) {
            return false;
        }
        if (a.getClauseId() == null || !a.getClauseId().equals(b.getClauseId())) {
            return false;
        }
        int aStart = a.getCharStart() == null ? 0 : a.getCharStart();
        int aEnd = a.getCharEnd() == null ? aStart : a.getCharEnd();
        int bStart = b.getCharStart() == null ? 0 : b.getCharStart();
        int bEnd = b.getCharEnd() == null ? bStart : b.getCharEnd();
        return aStart < bEnd && bStart < aEnd;
    }

    private static void addOverlap(RevisionItem item) {
        if (!item.getFlags().contains(RevisionFlag.OVERLAP_CONFLICT)) {
            item.getFlags().add(RevisionFlag.OVERLAP_CONFLICT);
        }
    }

    /** 有重叠标记时不能直接通过。 */
    private boolean hasOverlap(long reviewId) {
        for (RevisionItem item : store.findRevisions(reviewId)) {
            if (item.getFlags() != null && item.getFlags().contains(RevisionFlag.OVERLAP_CONFLICT)) {
                return true;
            }
        }
        return false;
    }

    /** 区间修订的原文必须仍等于当前条款切片。 */
    private boolean originalsStillMatch(long reviewId) {
        for (RevisionItem item : store.findRevisions(reviewId)) {
            RevisionTargetDto target = item.getTarget();
            if (target == null || target.getType() != RevisionTargetType.RANGE || target.getClauseId() == null) {
                continue;
            }
            ContractRepository.Clause clause = store.findClause(target.getClauseId());
            if (clause == null || !clause.text().equals(target.getOriginalText())) {
                return false;
            }
        }
        return true;
    }

    /** 按导出类型生成正文。docx 以 Base64 存放字节。 */
    private String exportContent(ExportType type, ReviewDetail review) {
        if (type == ExportType.OPINION_MARKDOWN) {
            return opinion(review);
        }
        if (type == ExportType.DOCX_REVISION) {
            ContractRepository.StoredDocument document = store.findDocument(review.getDocumentId());
            byte[] original = document == null ? new byte[0] : store.findOriginalBytes(review.getDocumentId());
            String fileName = document == null || document.upload() == null ? "" : document.upload().getFileName();
            String canonical = document == null ? "" : document.canonicalText();
            List<RevisionItem> visible = new ArrayList<>();
            for (RevisionItem item : store.findRevisions(review.getReviewId())) {
                // 跌破数字门槛的改写留在修订列表，不进默认导出。
                if (item.getFlags() == null || !item.getFlags().contains(RevisionFlag.FLOOR_DROPPED)) {
                    visible.add(item);
                }
            }
            byte[] docx = DocxRevisionWriter.write(original, fileName, canonical,
                    document == null || document.detail() == null ? List.of() : document.detail().getSourceAnchors(),
                    visible);
            return java.util.Base64.getEncoder().encodeToString(docx);
        }
        return "{\"reviewId\":" + review.getReviewId()
                + ",\"reviewPackageSha256\":\"" + review.getReviewPackageSha256() + "\"}";
    }

    /** 意见书四段。不把缺失的法律原文写成已核验依据。 */
    private String opinion(ReviewDetail review) {
        int redLines = 0;
        int insufficient = 0;
        for (FindingItem finding : store.findFindings(review.getReviewId())) {
            if (finding.isRedLine() && finding.getStatus() == CheckStatus.RISK) {
                redLines++;
            }
            if (finding.getStatus() == CheckStatus.INSUFFICIENT_EVIDENCE) {
                insufficient++;
            }
        }
        return """
                # 意见书
                本文件不能替代律师审查或正式法律意见。
                ## 能否在当前红线确认下继续谈
                未关闭红线 %d 条。未确认前不能签核通过。
                ## 签约前事项
                先处理红线和证据不足项，再谈其余修改。
                ## 谈判顺序
                先付款期限和责任上限，再争议解决和其他条款。
                ## 需要客户确认的事实
                证据不足 %d 条。法律合规在没有已发布核验快照时记为待核，不单列已核依据。
                """.formatted(redLines, insufficient);
    }

    /** 记下阶段输入和输出哈希。 */
    private void recordStep(ReviewDetail review, ReviewStage stage, String inputSha256, String outputSha256) {
        store.saveReviewStep(new ContractRepository.ReviewStep(
                store.nextId(), review.getReviewId(), stage, inputSha256, outputSha256));
    }

    /**
     * 写入待投递任务。进程内路径立刻执行；有队列时只留下任务。
     */
    void dispatch(ReviewDetail review, ReviewStage stage, String inputSha256) {
        String key = jobKey(review.getReviewId(), stage, inputSha256);
        ContractRepository.ReviewJob existing = store.findReviewJob(key);
        if (existing == null) {
            store.saveReviewJob(new ContractRepository.ReviewJob(
                    store.nextId(), review.getReviewId(), stage, inputSha256, key, ReviewJobStatus.PENDING));
        } else if (existing.status() == ReviewJobStatus.FAILED) {
            publisher.requeue(key);
        }
        if (inline) {
            publisher.deliver(key);
        }
    }

    /**
     * 消费一条阶段消息。审查、阶段或输入哈希对不上就跳过。
     *
     * @param message 队列消息
     */
    public void applyStage(ReviewStageMessage message) {
        if (message == null || message.messageKey() == null) {
            return;
        }
        ContractRepository.ReviewJob job = store.findReviewJob(message.messageKey());
        if (job == null || job.reviewId() != message.reviewId()
                || !job.inputSha256().equals(message.inputSha256())) {
            return;
        }
        applyJob(job);
    }

    /** 执行阶段。已经签核、阶段已往前，或同一输入已经记过阶段哈希时不再执行。 */
    private void applyJob(ContractRepository.ReviewJob job) {
        ReviewDetail review = store.findReview(job.reviewId());
        if (review == null || review.getStage() == ReviewStage.SIGNED) {
            return;
        }
        if (review.getStage() != ReviewStage.FAILED && review.getStage().getCode() > job.stage().getCode()) {
            return;
        }
        if (alreadyApplied(job.reviewId(), job.stage(), job.inputSha256())) {
            return;
        }
        if (job.stage() == ReviewStage.JUDGED) {
            judge(review, job.inputSha256());
        }
    }

    /** 跑检查并记下判定阶段。模型没有结果时审查失败，不记成功阶段，方便同一键重试。 */
    private void judge(ReviewDetail review, String inputSha256) {
        ContractRepository.StoredDocument document = store.findDocument(review.getDocumentId());
        if (document == null) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_NOT_FOUND);
        }
        boolean judged = runChecks(review, document);
        review.setStage(judged ? ReviewStage.JUDGED : ReviewStage.FAILED);
        review.setComplete(judged);
        review.setFailure(judged ? null : modelUnavailable());
        review.setUpdatedAt(Instant.now());
        store.saveReview(review);
        if (judged) {
            recordStep(review, ReviewStage.JUDGED, inputSha256,
                    Digests.sha256Hex(String.valueOf(store.findFindings(review.getReviewId()).size())));
        }
    }

    /** 同一审查、同一阶段、同一输入已经有阶段哈希。 */
    private boolean alreadyApplied(long reviewId, ReviewStage stage, String inputSha256) {
        for (ContractRepository.ReviewStep step : store.findReviewSteps(reviewId)) {
            if (step.stage() == stage && inputSha256.equals(step.inputSha256())) {
                return true;
            }
        }
        return false;
    }

    /** 审查、阶段和输入哈希组成稳定消息键。 */
    private static String jobKey(long reviewId, ReviewStage stage, String inputSha256) {
        return reviewId + ":" + stage.getCode() + ":" + inputSha256;
    }

    private <T> PageResponse<T> page(List<T> values, int page, int size) {
        int from = Math.min(Math.max(0, page - 1) * size, values.size());
        int to = Math.min(from + size, values.size());
        return PageResponse.of(values.size(), page, size, values.subList(from, to));
    }
}
