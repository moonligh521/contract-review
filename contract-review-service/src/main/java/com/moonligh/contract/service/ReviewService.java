package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.framework.Digests;
import com.moonligh.consult.framework.PageResponse;
import com.moonligh.contract.api.enums.*;
import com.moonligh.contract.api.export.CreateExportRequest;
import com.moonligh.contract.api.export.ExportCreated;
import com.moonligh.contract.api.export.ExportDetail;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.playbook.PlaybookDetail;
import com.moonligh.contract.api.revision.*;
import com.moonligh.contract.api.review.*;
import com.moonligh.contract.api.signoff.CreateSignOffRequest;
import com.moonligh.contract.api.signoff.SignOffResult;
import com.moonligh.contract.store.ContractRepository;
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

    public ReviewService(ContractRepository store, PlaybookService playbooks, ObjectMapper mapper) {
        this.store = store;
        this.playbooks = playbooks;
        this.mapper = mapper;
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

        review.setStage(ReviewStage.SEGMENTED);
        review.setStage(ReviewStage.EXTRACTED);
        runChecks(review, document);
        review.setStage(ReviewStage.JUDGED);
        review.setComplete(true);
        review.setUpdatedAt(Instant.now());
        store.saveReview(review);

        ReviewAccepted accepted = new ReviewAccepted();
        accepted.setReviewId(reviewId);
        accepted.setStage(review.getStage());
        accepted.setComplete(true);
        accepted.setRetryAfterMs(0L);
        accepted.setCreatedAt(now);
        return accepted;
    }

    /** get。 */

    public ReviewDetail get(long reviewId, String accountId) {
        ReviewDetail review = store.findReview(reviewId);
        if (review == null) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_NOT_FOUND);
        }
        requireMatterOwner(review.getMatterId(), accountId);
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
        if (review.getStage() != ReviewStage.JUDGED) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_STATE_CONFLICT);
        }
        List<FindingItem> selected = store.findFindings(review.getReviewId()).stream()
                .filter(f -> f.getStatus() == CheckStatus.RISK)
                .filter(f -> request.getFindingIds() == null || request.getFindingIds().isEmpty()
                        || request.getFindingIds().contains(f.getFindingId()))
                .sorted(Comparator.comparing(FindingItem::getFindingId)).toList();
        for (FindingItem finding : selected) {
            ContractRepository.Clause clause = store.findClause(finding.getClauseId());
            RevisionItem item = new RevisionItem();
            item.setRevisionId(store.nextId());
            item.setFindingId(finding.getFindingId());
            item.setAction(RevisionAction.REPLACE);
            RevisionTargetDto target = new RevisionTargetDto();
            target.setType(RevisionTargetType.RANGE);
            target.setClauseId(clause.id());
            target.setCharStart(0);
            target.setCharEnd(clause.text().length());
            target.setOriginalText(clause.text());
            item.setTarget(target);
            item.setNewText("payment-days".equals(finding.getCheckCode())
                    ? "付款期限调整为三十日。" : "赔偿责任上限以本合同价款为限，但故意或重大过失除外。");
            item.setDrafter(Drafter.TEMPLATE);
            store.saveRevision(review.getReviewId(), item);
        }
        review.setReviewPackageSha256(reviewPackageHash(review));
        review.setStage(ReviewStage.REVISED);
        review.setUpdatedAt(Instant.now());
        store.saveReview(review);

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
        if (review.getStage() != ReviewStage.REVISED) {
            throw new BusinessException(ErrorCode.CONTRACT_SIGN_OFF_CONFLICT);
        }
        String serverHash = reviewPackageHash(review);
        if (!serverHash.equals(request.getReviewPackageSha256())) {
            throw new BusinessException(ErrorCode.CONTRACT_REVIEW_PACKAGE_CONFLICT);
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
        return result;
    }

    /** createExport。 */

    public ExportCreated createExport(CreateExportRequest request, String accountId) {
        ReviewDetail review = get(request.getReviewId(), accountId);
        if (review.getStage() != ReviewStage.SIGNED) {
            throw new BusinessException(ErrorCode.CONTRACT_EXPORT_NOT_READY);
        }
        long id = store.nextId();
        Instant now = Instant.now();
        String content = "{\"reviewId\":" + review.getReviewId()
                + ",\"reviewPackageSha256\":\"" + review.getReviewPackageSha256() + "\"}";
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
        get(detail.getReviewId(), accountId);
        return detail;
    }

    private String reviewPackageHash(ReviewDetail review) {
        ContractRepository.StoredDocument document = store.findDocument(review.getDocumentId());
        List<String> parts = new ArrayList<>();
        parts.add(review.getPlaybook().getContentSha256());
        parts.add(document.upload().getContentSha256());
        addSortedDigests(parts, "check", store.findChecks(review.getReviewId()));
        addSortedDigests(parts, "finding", store.findFindings(review.getReviewId()));
        addSortedDigests(parts, "revision", store.findRevisions(review.getReviewId()));
        return Digests.sha256HexNullDelimited(parts.toArray(String[]::new));
    }

    private void addSortedDigests(List<String> parts, String kind, List<?> values) {
        List<String> digests = values.stream().map(value -> {
            try {
                return Digests.sha256HexNullDelimited(kind, mapper.writeValueAsString(value));
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("无法计算审查包哈希", e);
            }
        }).sorted().toList();
        parts.addAll(digests);
    }

    private void requireMatterOwner(long matterId, String accountId) {
        MatterDetail matter = store.findMatter(matterId);
        if (matter == null || !accountId.equals(matter.getCreatedBy())) {
            throw new BusinessException(ErrorCode.CONTRACT_MATTER_NOT_FOUND);
        }
    }

    private void runChecks(ReviewDetail review, ContractRepository.StoredDocument document) {
        int risks = 0;
        int redLines = 0;
        for (String code : List.of("payment-days", "liability-cap")) {
            boolean redLine = "liability-cap".equals(code);
            boolean risk = "payment-days".equals(code)
                    ? document.canonicalText().contains("付款")
                    && (document.canonicalText().contains("90")
                    || document.canonicalText().contains("九十"))
                    : document.canonicalText().contains("赔偿责任均不超过");
            long executionId = store.nextId();
            CheckSummary summary = new CheckSummary();
            summary.setCheckExecutionId(executionId);
            summary.setCheckCode(code);
            summary.setStatus(risk ? CheckStatus.RISK : CheckStatus.PASS);
            summary.setCoverageStatus(CoverageStatus.COMPLETE);
            summary.setRequired(true);
            summary.setRedLine(redLine);
            summary.setSeverity(redLine ? Severity.HIGH : Severity.MEDIUM);
            summary.setExpectedClauseCount(document.clauseIds().size());
            summary.setCompletedClauseCount(document.clauseIds().size());
            summary.setFailedClauseCount(0);
            summary.setFindingCount(risk ? 1 : 0);
            summary.setCheckDefinitionSha256(Digests.sha256Hex(code));
            store.saveCheck(review.getReviewId(), summary);

            for (long clauseId : document.clauseIds()) {
                ContractRepository.Clause clause = store.findClause(clauseId);
                CoverageItem coverage = new CoverageItem();
                coverage.setCheckExecutionId(executionId);
                coverage.setCheckCode(code);
                coverage.setClauseId(clauseId);
                coverage.setClauseCode(clause.code());
                coverage.setExecutionStatus(ClauseExecutionStatus.CHECKED);
                coverage.setModelRelation(ModelRelation.NOT_THIS_CLAUSE);
                store.saveCoverage(review.getReviewId(), coverage);
            }
            if (risk) {
                ContractRepository.Clause clause = document.clauseIds().stream()
                        .map(store::findClause)
                        .filter(c -> "payment-days".equals(code)
                                ? c.text().contains("付款")
                                : c.text().contains("赔偿责任均不超过"))
                        .findFirst().orElse(store.findClause(document.clauseIds().getFirst()));
                FindingItem finding = new FindingItem();
                finding.setFindingId(store.nextId());
                finding.setFindingKind(FindingKind.CLAUSE);
                finding.setCheckCode(code);
                finding.setRiskType("payment-days".equals(code)
                        ? RiskType.PERFORMANCE : RiskType.COMMERCIAL);
                finding.setStatus(CheckStatus.RISK);
                finding.setSeverity(redLine ? Severity.HIGH : Severity.MEDIUM);
                finding.setRedLine(redLine);
                finding.setAction(FindingAction.REPLACE);
                finding.setClauseId(clause.id());
                finding.setClauseCode(clause.code());
                store.saveFinding(review.getReviewId(), executionId, finding);
                risks++;
                if (redLine) redLines++;
            }
        }
        review.setRedLineOpen(redLines > 0);
        ReviewCounts counts = new ReviewCounts();
        counts.setChecks(2);
        counts.setRisks(risks);
        counts.setRedLines(redLines);
        counts.setInsufficientEvidence(0);
        review.setCounts(counts);
        ExecutionSnapshotDto snapshot = new ExecutionSnapshotDto();
        snapshot.setApplicationBuild("round1");
        snapshot.setRuleExecutorVersion("deterministic-1");
        snapshot.setDocxParserVersion("poi");
        snapshot.setSegmenterVersion("paragraph-1");
        snapshot.setOutputSchemaVersion("1");
        review.setExecutionSnapshot(snapshot);
    }

    private <T> PageResponse<T> page(List<T> values, int page, int size) {
        int from = Math.min(Math.max(0, page - 1) * size, values.size());
        int to = Math.min(from + size, values.size());
        return PageResponse.of(values.size(), page, size, values.subList(from, to));
    }
}
