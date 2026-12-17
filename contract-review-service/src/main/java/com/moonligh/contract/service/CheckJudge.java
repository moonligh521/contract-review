package com.moonligh.contract.service;

import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.enums.BasisType;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.PartySide;
import com.moonligh.contract.api.enums.ClauseExecutionStatus;
import com.moonligh.contract.api.enums.CoverageMode;
import com.moonligh.contract.api.enums.CoverageStatus;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.FindingKind;
import com.moonligh.contract.api.enums.ModelRelation;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.Severity;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.enums.TemporalApplicability;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.CheckSummary;
import com.moonligh.contract.api.review.CoverageItem;
import com.moonligh.contract.api.review.EvidenceDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.FindingLegalBasisItem;
import com.moonligh.contract.api.review.ReviewCounts;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.FindingDedup;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 按已发布 checks 顺序判定。确定性检查读条款里的天数、金额和机构；检索检查只接受条款原文切片。 */
final class CheckJudge {
    private final ContractRepository store;
    private final ClauseVerifier verifier;

    CheckJudge(ContractRepository store) {
        this(store, ExampleQuestionVerifier::verify);
    }

    /** 用指定核验器判定。生产路径用示例包的本地核验。 */
    CheckJudge(ContractRepository store, ClauseVerifier verifier) {
        this.store = store;
        this.verifier = verifier;
    }

    /** 模型问题没有本地核验时返回 false，调用方把审查标为失败。 */
    boolean run(ReviewDetail review, ContractRepository.StoredDocument document, List<CheckDefinitionDto> checks) {
        List<ContractRepository.Clause> clauses = document.clauseIds().stream().map(store::findClause).toList();
        // 判定前先合并解析器和模型。两边归一化不同则标为冲突。
        List<ContractRepository.Cell> cells = reconcile(document.upload().getDocumentId());
        int risks = 0;
        int redLines = 0;
        int insufficient = 0;
        boolean modelMissing = false;
        for (CheckDefinitionDto check : checks) {
            Outcome outcome = judge(review, document, check, clauses, cells);
            if (outcome.modelMissing) {
                modelMissing = true;
            }
            if (outcome.status == CheckStatus.RISK) {
                risks += outcome.findings;
            }
            if (outcome.status == CheckStatus.INSUFFICIENT_EVIDENCE) {
                insufficient++;
            }
            if (check.isRedLine() && outcome.status != CheckStatus.PASS) {
                redLines++;
            }
        }
        // 同一事项的其他文档数值不一致时，补一条一致性风险。
        for (FindingItem cross : CrossDocumentConsistency.findings(store, review)) {
            long executionId = store.nextId();
            CheckSummary summary = new CheckSummary();
            summary.setCheckExecutionId(executionId);
            summary.setCheckCode(cross.getCheckCode());
            summary.setStatus(CheckStatus.RISK);
            summary.setCoverageStatus(CoverageStatus.COMPLETE);
            summary.setRequired(false);
            summary.setRedLine(false);
            summary.setSeverity(Severity.HIGH);
            summary.setExpectedClauseCount(0);
            summary.setCompletedClauseCount(0);
            summary.setFailedClauseCount(0);
            summary.setFindingCount(1);
            summary.setCheckDefinitionSha256(Digests.sha256Hex(cross.getCheckCode()));
            store.saveCheck(review.getReviewId(), summary);
            store.saveFinding(review.getReviewId(), executionId, cross);
            risks++;
        }
        review.setRedLineOpen(redLines > 0);
        ReviewCounts counts = new ReviewCounts();
        counts.setChecks(checks.size());
        counts.setRisks(risks);
        counts.setRedLines(redLines);
        counts.setInsufficientEvidence(insufficient);
        review.setCounts(counts);
        return !modelMissing;
    }

    private Outcome judge(ReviewDetail review, ContractRepository.StoredDocument document,
                          CheckDefinitionDto check, List<ContractRepository.Clause> clauses,
                          List<ContractRepository.Cell> cells) {
        long executionId = store.nextId();
        // 覆盖行外键指向这次执行。先落下执行行，MySQL 才接受后面的覆盖。
        saveSummary(review, check, executionId, CheckStatus.INSUFFICIENT_EVIDENCE, CoverageStatus.INCOMPLETE,
                clauses.size(), 0, 0);
        // 全文检查先为每条条款记待检查，查完再改成已检查。
        if (check.getCoverageMode() == CoverageMode.FULL_SCAN) {
            for (ContractRepository.Clause clause : clauses) {
                saveCoverage(review, check, clause, executionId, ClauseExecutionStatus.PENDING, null);
            }
        }
        if (check.getMatcher() == com.moonligh.contract.api.enums.Matcher.DETERMINISTIC) {
            return deterministic(review, document, check, clauses, cells, executionId);
        }
        return retrieve(review, document, check, clauses, executionId);
    }

    private Outcome deterministic(ReviewDetail review, ContractRepository.StoredDocument document,
                                  CheckDefinitionDto check, List<ContractRepository.Clause> clauses,
                                  List<ContractRepository.Cell> cells, long executionId) {
        List<Hit> hits = new ArrayList<>();
        // 冲突条款记证据不足，其他条款继续比较，不把整次检查收成一条。
        List<Long> conflicted = new ArrayList<>();
        for (ContractRepository.Cell cell : cells) {
            if (!concerns(check, cell) || cell.status() != EntityCellStatus.CONFLICT) {
                continue;
            }
            if (conflicted.contains(cell.clauseId())) {
                continue;
            }
            conflicted.add(cell.clauseId());
            hits.add(new Hit(clauseOf(clauses, cell.clauseId()), CheckStatus.INSUFFICIENT_EVIDENCE, null));
        }
        List<ContractRepository.Cell> comparable = new ArrayList<>();
        for (ContractRepository.Cell cell : cells) {
            if (cell.status() != EntityCellStatus.CONFLICT) {
                comparable.add(cell);
            }
        }
        hits.addAll(switch (check.getCheckCode()) {
            case "payment-days" -> numberHits(clauses, usable(cells, EntityType.PAYMENT_PERIOD_DAYS),
                    threshold(check, 30));
            case "delay-damages" -> numberHits(clauses, usable(cells, EntityType.DELAY_DAMAGES_DAILY_PER_10000),
                    threshold(check, 5));
            case "dispute-forum" -> presentHits(clauses, usable(cells, EntityType.DISPUTE_FORUM));
            case "amount-words" -> amountHits(clauses, comparable);
            case "party-name-stable" -> partyHits(clauses, comparable);
            default -> List.of();
        });
        markAllChecked(review, check, clauses, executionId, null);
        return finish(review, document, check, clauses, executionId, hits, true);
    }

    private Outcome retrieve(ReviewDetail review, ContractRepository.StoredDocument document,
                             CheckDefinitionDto check, List<ContractRepository.Clause> clauses,
                             long executionId) {
        // 普通检索只有在嵌入盖住全部词面候选时才改用嵌入。
        List<ContractRepository.Clause> overlap = candidates(check, clauses);
        List<ContractRepository.Clause> candidates = overlap;
        if (check.getCoverageMode() == CoverageMode.RETRIEVAL) {
            candidates = RecallGate.choose(overlap, EmbeddingRetriever.candidates(check, clauses));
        }
        if (check.getCoverageMode() == CoverageMode.RETRIEVAL && candidates.isEmpty()) {
            markAllChecked(review, check, clauses, executionId, ModelRelation.NOT_THIS_CLAUSE);
            Hit hit = new Hit(null, CheckStatus.INSUFFICIENT_EVIDENCE, null);
            return finish(review, document, check, clauses, executionId, List.of(hit), false);
        }
        List<ContractRepository.Clause> scanned = check.getCoverageMode() == CoverageMode.FULL_SCAN
                ? clauses : candidates;
        List<Hit> hits = new ArrayList<>();
        boolean voidQuote = false;
        boolean missing = false;
        for (ContractRepository.Clause clause : scanned) {
            // 核验器可以带上模型建议的条号。依据只认规则包里的引用，不读这个条号。
            ExampleQuestionVerifier.Verdict verdict = verifier.verify(check.getCheckCode(),
                    check.getVerifyQuestion(), clause.text());
            if (verdict == null) {
                missing = true;
                saveCoverage(review, check, clause, executionId, ClauseExecutionStatus.CHECKED, ModelRelation.NOT_THIS_CLAUSE);
                continue;
            }
            // 引用必须落在条款里，并且和切片相同。越界或对不上就作废这一对。
            if (verdict.relation() != ModelRelation.NOT_THIS_CLAUSE
                    && !quoteInside(clause.text(), verdict)) {
                voidQuote = true;
                saveCoverage(review, check, clause, executionId, ClauseExecutionStatus.CHECKED, null);
                continue;
            }
            saveCoverage(review, check, clause, executionId, ClauseExecutionStatus.CHECKED, verdict.relation());
            if (verdict.relation() == ModelRelation.VIOLATES) {
                hits.add(new Hit(clause, CheckStatus.RISK, evidence(clause, verdict.start(), verdict.end(), verdict.quote())));
            }
        }
        if (missing) {
            saveSummary(review, check, executionId, CheckStatus.INSUFFICIENT_EVIDENCE, CoverageStatus.INCOMPLETE,
                    clauses.size(), 0, 0);
            return new Outcome(CheckStatus.INSUFFICIENT_EVIDENCE, 0, true);
        }
        if (voidQuote) {
            Hit hit = new Hit(null, CheckStatus.INSUFFICIENT_EVIDENCE, null);
            return finish(review, document, check, clauses, executionId, List.of(hit), false);
        }
        boolean applicable = scanned.stream().anyMatch(clause -> {
            ExampleQuestionVerifier.Verdict verdict = verifier.verify(check.getCheckCode(),
                    check.getVerifyQuestion(), clause.text());
            return verdict != null && verdict.relation() != ModelRelation.NOT_THIS_CLAUSE;
        });
        if (!applicable) {
            CheckStatus status = check.isRequired() && check.getCoverageMode() == CoverageMode.FULL_SCAN
                    ? CheckStatus.NOT_FOUND
                    : check.getCoverageMode() == CoverageMode.RETRIEVAL
                    ? CheckStatus.INSUFFICIENT_EVIDENCE
                    : CheckStatus.PASS;
            if (status == CheckStatus.PASS) {
                saveSummary(review, check, executionId, CheckStatus.PASS, CoverageStatus.COMPLETE,
                        clauses.size(), clauses.size(), 0);
                return new Outcome(CheckStatus.PASS, 0, false);
            }
            return finish(review, document, check, clauses, executionId,
                    List.of(new Hit(null, status, null)), false);
        }
        return finish(review, document, check, clauses, executionId, hits, false);
    }

    /** 引用的起止在条款内，且切片与引用相同。 */
    private static boolean quoteInside(String clause, ExampleQuestionVerifier.Verdict verdict) {
        int start = verdict.start();
        int end = verdict.end();
        if (clause == null || verdict.quote() == null || start < 0 || end < start || end > clause.length()) {
            return false;
        }
        return clause.substring(start, end).equals(verdict.quote());
    }

    private Outcome finish(ReviewDetail review, ContractRepository.StoredDocument document,
                           CheckDefinitionDto check, List<ContractRepository.Clause> clauses,
                           long executionId, List<Hit> hits, boolean deterministicPassWhenEmpty) {
        boolean risk = hits.stream().anyMatch(hit -> hit.status == CheckStatus.RISK);
        boolean insufficient = hits.stream().anyMatch(hit -> hit.status == CheckStatus.INSUFFICIENT_EVIDENCE);
        boolean missing = hits.stream().anyMatch(hit -> hit.status == CheckStatus.NOT_FOUND);
        CheckStatus status;
        if (risk) {
            status = CheckStatus.RISK;
        } else if (insufficient) {
            status = CheckStatus.INSUFFICIENT_EVIDENCE;
        } else if (missing) {
            status = CheckStatus.NOT_FOUND;
        } else if (hits.isEmpty() && deterministicPassWhenEmpty && !check.isRequired()) {
            status = CheckStatus.PASS;
        } else if (hits.isEmpty() && check.isRequired()
                && check.getMatcher() == com.moonligh.contract.api.enums.Matcher.DETERMINISTIC
                && !"delay-damages".equals(check.getCheckCode()) && !"amount-words".equals(check.getCheckCode())) {
            status = CheckStatus.NOT_FOUND;
            hits = List.of(new Hit(null, CheckStatus.NOT_FOUND, null));
        } else {
            status = CheckStatus.PASS;
        }
        // 覆盖没齐时不能把没看到的条款说成合同缺失。
        if (status == CheckStatus.NOT_FOUND && !absenceProven(clauses.size(), coverageOf(review, executionId))) {
            status = CheckStatus.INSUFFICIENT_EVIDENCE;
            hits = List.of(new Hit(null, CheckStatus.INSUFFICIENT_EVIDENCE, null));
        }
        int stored = 0;
        for (Hit hit : hits) {
            if (hit.status == CheckStatus.PASS) {
                continue;
            }
            FindingItem finding = finding(review, document, check, executionId, hit);
            if (alreadyRecorded(review.getReviewId(), finding)) {
                continue;
            }
            store.saveFinding(review.getReviewId(), executionId, finding);
            stored++;
        }
        List<CoverageItem> coverage = coverageOf(review, executionId);
        // 已检查或已过滤的条款计入完成数。
        int completed = 0;
        for (CoverageItem item : coverage) {
            if (item.getExecutionStatus() == ClauseExecutionStatus.CHECKED
                    || item.getExecutionStatus() == ClauseExecutionStatus.FILTERED) {
                completed++;
            }
        }
        CoverageStatus coverageStatus = passRiskAndInsufficient(hits) || completed != clauses.size()
                ? CoverageStatus.INCOMPLETE : CoverageStatus.COMPLETE;
        saveSummary(review, check, executionId, status, coverageStatus, clauses.size(), completed, stored);
        return new Outcome(status, stored, false);
    }

    private FindingItem finding(ReviewDetail review, ContractRepository.StoredDocument document,
                                CheckDefinitionDto check, long executionId, Hit hit) {
        FindingItem finding = new FindingItem();
        finding.setFindingId(store.nextId());
        finding.setFindingKind(hit.clause == null ? FindingKind.ABSENCE : FindingKind.CLAUSE);
        finding.setCheckCode(check.getCheckCode());
        finding.setRiskType(check.getRiskType());
        finding.setStatus(hit.status);
        finding.setSeverity(check.getSeverity());
        finding.setRedLine(check.isRedLine());
        finding.setAction(hit.status == CheckStatus.PASS ? FindingAction.REPORT_ONLY : check.getAction());
        // 确定性检查碰到冲突时只批注，不按规则动作改合同。
        if (hit.status == CheckStatus.INSUFFICIENT_EVIDENCE
                && check.getMatcher() == com.moonligh.contract.api.enums.Matcher.DETERMINISTIC) {
            finding.setAction(FindingAction.COMMENT);
        }
        finding.setEvidence(hit.evidence);
        if (hit.clause != null) {
            finding.setClauseId(hit.clause.id());
            finding.setClauseCode(hit.clause.code());
        } else {
            finding.setAbsenceCoverageCheckExecutionId(executionId);
            if (hit.status == CheckStatus.INSUFFICIENT_EVIDENCE || check.getAction() != FindingAction.INSERT) {
                finding.setAction(FindingAction.COMMENT);
            }
        }
        if (check.getRiskType() == RiskType.LEGAL_COMPLIANCE && hit.status == CheckStatus.RISK) {
            // 不从条款里猜签订或解除日期。发现上已有事实日期才优先使用。
            // 条款原文只交给法条召回。没有条款时用空串。
            String clauseText = hit.clause == null ? "" : hit.clause.text();
            bindLegalBasis(finding, check, store.findLegalBases(), finding.getFactDate(), asOf(review), clauseText);
        }
        if (finding.getStatus() == CheckStatus.INSUFFICIENT_EVIDENCE
                && check.getRiskType() == RiskType.LEGAL_COMPLIANCE) {
            finding.setAction(FindingAction.COMMENT);
        }
        return finding;
    }

    /** 同一审查里相同去重键不重复写入。有条款时键含区间，没有条款时键含状态。 */
    private boolean alreadyRecorded(long reviewId, FindingItem finding) {
        String key = FindingDedup.key(finding);
        for (FindingItem existing : store.findFindings(reviewId)) {
            if (key.equals(FindingDedup.key(existing))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 按事实日期或事项日期挂依据。日期无法确定时记为需补充事实，不选快照。
     *
     * @param finding 正在写入的发现
     * @param check 检查定义
     * @param snapshots 已保存的快照
     * @param factDate 这条发现自己的事实日期，可空
     * @param matterDate 事项的法律适用日，可空
     * @param clauseText 当前条款原文。没有条款时为空串
     */
    static void bindLegalBasis(FindingItem finding, CheckDefinitionDto check,
                               List<LegalBasisSnapshotDetail> snapshots,
                               LocalDate factDate, LocalDate matterDate, String clauseText) {
        // 只把发现自己的日期记下，不用事项日期回填。
        if (factDate != null) {
            finding.setFactDate(factDate);
        }
        LocalDate date = LegalBasisResolver.behaviorDate(factDate, matterDate);
        String article = check.getLegalBasisRefs() == null || check.getLegalBasisRefs().isEmpty()
                ? null : check.getLegalBasisRefs().getFirst().getArticleNumber();
        // 没有行为日期时不能选版本，也不能写成已核法律风险。
        if (date == null) {
            finding.setStatus(CheckStatus.INSUFFICIENT_EVIDENCE);
            finding.setAction(FindingAction.COMMENT);
            FindingLegalBasisItem basis = new FindingLegalBasisItem();
            if (check.getLegalBasisRefs() != null && !check.getLegalBasisRefs().isEmpty()) {
                basis.setBasisType(check.getLegalBasisRefs().getFirst().getBasisType());
                basis.setDocumentName(check.getLegalBasisRefs().getFirst().getDocumentName());
                basis.setArticleNumber(article);
            }
            basis.setTemporalApplicability(TemporalApplicability.NEEDS_FACT);
            basis.setApplicabilityExplanation("待核法律风险");
            finding.setLegalBases(List.of(basis));
            return;
        }
        String documentName = check.getLegalBasisRefs() == null || check.getLegalBasisRefs().isEmpty()
                ? null : check.getLegalBasisRefs().getFirst().getDocumentName();
        // 先按条号或原文召回，再交给日期选择。
        List<LegalBasisSnapshotDetail> pool = LawArticleRetriever.retrieve(
                documentName, article, clauseText, snapshots);
        String articleForResolver = article;
        if (article == null || article.isBlank()) {
            articleForResolver = pool.isEmpty() ? null : pool.getFirst().getArticleNumber();
        }
        LegalBasisSnapshotDetail snapshot = LegalBasisResolver.applicable(pool, articleForResolver, date);
        if (snapshot != null && !LawSourcePort.accepts(snapshot)) {
            snapshot = null;
        }
        if (snapshot == null) {
            finding.setStatus(CheckStatus.INSUFFICIENT_EVIDENCE);
            finding.setAction(FindingAction.COMMENT);
            return;
        }
        FindingLegalBasisItem basis = new FindingLegalBasisItem();
        basis.setSnapshotId(snapshot.getSnapshotId());
        basis.setBasisType(check.getLegalBasisRefs().getFirst().getBasisType());
        basis.setDocumentName(snapshot.getDocumentName());
        basis.setArticleNumber(snapshot.getArticleNumber());
        basis.setVersionNo(snapshot.getVersionNo());
        basis.setSourceVerification(snapshot.getSourceVerification());
        basis.setValidityStatus(snapshot.getValidityStatus());
        basis.setTemporalApplicability(snapshot.getTemporalApplicability());
        basis.setOriginalText(snapshot.getOriginalText());
        basis.setContentSha256(snapshot.getContentSha256());
        // 选出的快照已经落在行为日期里。快照自己没标时间适用时，记为适用。
        if (basis.getTemporalApplicability() == null) {
            basis.setTemporalApplicability(TemporalApplicability.APPLICABLE);
        }
        basis.setApplicabilityExplanation("免责条款未排除故意或重大过失");
        finding.setLegalBases(List.of(basis));
        // 没有已核验且时间适用的直接依据时，不能写成法律风险。
        if (!directBasis(basis)) {
            finding.setStatus(CheckStatus.INSUFFICIENT_EVIDENCE);
            finding.setAction(FindingAction.COMMENT);
            basis.setApplicabilityExplanation("待核法律风险");
        }
    }

    /** 直接依据、来源已核验，并且时间适用。 */
    private static boolean directBasis(FindingLegalBasisItem basis) {
        return basis.getBasisType() == BasisType.DIRECT
                && basis.getSourceVerification() == SourceVerification.VERIFIED
                && basis.getTemporalApplicability() == TemporalApplicability.APPLICABLE;
    }

    /** 行为日期取事项的法律适用日。没有事项或没有日期时不能挂已核依据。 */
    private LocalDate asOf(ReviewDetail review) {
        if (review.getMatterId() == null) {
            return null;
        }
        MatterDetail matter = store.findMatter(review.getMatterId());
        return matter == null ? null : matter.getLegalAsOfDate();
    }

    /** 期望数等于已完成数，且没有失败或仍待检查的条款，才允许缺失结论。 */
    static boolean absenceProven(int expected, List<CoverageItem> coverage) {
        // 条数对不上，不能证明已经看完。
        if (coverage == null || coverage.size() != expected) {
            return false;
        }
        int completed = 0;
        // 失败、仍待检查、或过滤却没有版本和原因，都不算看完。
        for (CoverageItem item : coverage) {
            if (item.getExecutionStatus() == ClauseExecutionStatus.FAILED) {
                return false;
            }
            if (item.getExecutionStatus() == ClauseExecutionStatus.CHECKED) {
                completed++;
                continue;
            }
            if (item.getExecutionStatus() == ClauseExecutionStatus.FILTERED
                    && item.getFilter() != null
                    && item.getFilter().getFilterVersion() != null
                    && item.getFilter().getReason() != null
                    && !item.getFilter().getReason().isBlank()) {
                completed++;
                continue;
            }
            return false;
        }
        return completed == expected;
    }

    /** 同一检查里通过、风险和证据不足都出现时，覆盖记为不完整。 */
    private static boolean passRiskAndInsufficient(List<Hit> hits) {
        boolean pass = false;
        boolean risk = false;
        boolean insufficient = false;
        // 逐条结论看三种是否都出现。
        for (Hit hit : hits) {
            if (hit.status == CheckStatus.PASS) {
                pass = true;
            } else if (hit.status == CheckStatus.RISK) {
                risk = true;
            } else if (hit.status == CheckStatus.INSUFFICIENT_EVIDENCE) {
                insufficient = true;
            }
        }
        return pass && risk && insufficient;
    }

    /** 取出这一次检查写下的覆盖。 */
    private List<CoverageItem> coverageOf(ReviewDetail review, long executionId) {
        List<CoverageItem> matched = new ArrayList<>();
        // 只留这一次检查的覆盖行。
        for (CoverageItem item : store.findCoverage(review.getReviewId())) {
            if (item.getCheckExecutionId() != null && item.getCheckExecutionId().equals(executionId)) {
                matched.add(item);
            }
        }
        return matched;
    }

    private void markAllChecked(ReviewDetail review, CheckDefinitionDto check,
                                List<ContractRepository.Clause> clauses, long executionId,
                                ModelRelation relation) {
        for (ContractRepository.Clause clause : clauses) {
            saveCoverage(review, check, clause, executionId, ClauseExecutionStatus.CHECKED, relation);
        }
    }

    /** 写入或更新一条条款覆盖。全文检查先待检查，查完改为已检查。 */
    private void saveCoverage(ReviewDetail review, CheckDefinitionDto check, ContractRepository.Clause clause,
                              long executionId, ClauseExecutionStatus status, ModelRelation relation) {
        CoverageItem coverage = new CoverageItem();
        coverage.setCheckExecutionId(executionId);
        coverage.setCheckCode(check.getCheckCode());
        coverage.setClauseId(clause.id());
        coverage.setClauseCode(clause.code());
        coverage.setExecutionStatus(status);
        coverage.setModelRelation(relation);
        store.saveCoverage(review.getReviewId(), coverage);
    }

    private void saveSummary(ReviewDetail review, CheckDefinitionDto check, long executionId, CheckStatus status,
                             CoverageStatus coverageStatus, int expected, int completed, int findings) {
        CheckSummary summary = new CheckSummary();
        summary.setCheckExecutionId(executionId);
        summary.setCheckCode(check.getCheckCode());
        summary.setStatus(status);
        summary.setCoverageStatus(coverageStatus);
        summary.setRequired(check.isRequired());
        summary.setRedLine(check.isRedLine());
        summary.setSeverity(check.getSeverity());
        summary.setExpectedClauseCount(expected);
        summary.setCompletedClauseCount(completed);
        summary.setFailedClauseCount(0);
        summary.setFindingCount(findings);
        summary.setCheckDefinitionSha256(Digests.sha256Hex(check.getCheckCode()));
        store.saveCheck(review.getReviewId(), summary);
    }

    /**
     * 词面候选。嵌入是否替换由调用处的门槛决定。
     *
     * @param check 检查定义
     * @param clauses 当前文档条款
     * @return 词面候选
     */
    private static List<ContractRepository.Clause> candidates(CheckDefinitionDto check,
                                                              List<ContractRepository.Clause> clauses) {
        return OverlapRetriever.candidates(check, clauses);
    }

    /** 同一条款、同一类型、同一方两边值不同时标为冲突。 */
    private List<ContractRepository.Cell> reconcile(long documentId) {
        List<ContractRepository.Cell> cells = store.findCells(documentId);
        List<Long> seen = new ArrayList<>();
        for (ContractRepository.Cell cell : cells) {
            if (seen.contains(cell.id())) {
                continue;
            }
            List<ContractRepository.Cell> group = new ArrayList<>();
            for (ContractRepository.Cell other : cells) {
                // 同一条款、同一类型、同一方放在一组。
                if (other.clauseId() == cell.clauseId() && other.entityType() == cell.entityType()
                        && other.partySide() == cell.partySide()) {
                    group.add(other);
                    seen.add(other.id());
                }
            }
            EntityCellStatus next = groupStatus(group);
            for (ContractRepository.Cell member : group) {
                if (member.status() != next) {
                    store.updateCellStatus(member.id(), next);
                }
            }
        }
        return store.findCells(documentId);
    }

    /** 一组单元格应有的状态。 */
    private static EntityCellStatus groupStatus(List<ContractRepository.Cell> group) {
        boolean parser = false;
        boolean model = false;
        for (ContractRepository.Cell cell : group) {
            if (cell.source() == EntitySource.PARSER) {
                parser = true;
            }
            if (cell.source() == EntitySource.MODEL) {
                model = true;
            }
        }
        // 只有一边时保持单来源，两边都在才比较归一化值。
        if (!parser || !model) {
            return EntityCellStatus.SINGLE_SOURCE;
        }
        ContractRepository.Cell first = group.getFirst();
        for (ContractRepository.Cell cell : group) {
            if (!sameValue(first, cell)) {
                return EntityCellStatus.CONFLICT;
            }
        }
        return EntityCellStatus.CONFIRMED;
    }

    /** 文本、数值和责任上限基础是否相同。 */
    private static boolean sameValue(ContractRepository.Cell left, ContractRepository.Cell right) {
        if (left.liabilityCapBasis() != right.liabilityCapBasis()) {
            return false;
        }
        String leftText = left.textValue() == null ? "" : left.textValue();
        String rightText = right.textValue() == null ? "" : right.textValue();
        if (!leftText.equals(rightText)) {
            return false;
        }
        if (left.numberValue() == null || right.numberValue() == null) {
            return left.numberValue() == null && right.numberValue() == null;
        }
        return left.numberValue().compareTo(right.numberValue()) == 0;
    }

    /** 这个单元格是不是当前检查要读的类型。 */
    private static boolean concerns(CheckDefinitionDto check, ContractRepository.Cell cell) {
        if ("amount-words".equals(check.getCheckCode())) {
            return cell.entityType() == EntityType.AMOUNT_IN_FIGURES
                    || cell.entityType() == EntityType.AMOUNT_IN_WORDS;
        }
        return check.getPredicate() != null && cell.entityType() == check.getPredicate().getEntity();
    }

    /** 取指定类型里没有冲突的单元格。 */
    private static List<ContractRepository.Cell> usable(List<ContractRepository.Cell> cells, EntityType type) {
        List<ContractRepository.Cell> matched = new ArrayList<>();
        for (ContractRepository.Cell cell : cells) {
            if (cell.entityType() == type && cell.status() != EntityCellStatus.CONFLICT) {
                matched.add(cell);
            }
        }
        return matched;
    }

    /** 数值超过阈值记风险，否则记通过。 */
    private static List<Hit> numberHits(List<ContractRepository.Clause> clauses,
                                        List<ContractRepository.Cell> cells, int max) {
        List<Hit> hits = new ArrayList<>();
        BigDecimal limit = BigDecimal.valueOf(max);
        for (ContractRepository.Cell cell : cells) {
            if (cell.numberValue() == null) {
                continue;
            }
            ContractRepository.Clause clause = clauseOf(clauses, cell.clauseId());
            if (clause == null) {
                continue;
            }
            // 区间用单元格自己的起止，同一条款两处偏离才能分开。
            int relativeStart = Math.max(0, cell.charStart() - clause.start());
            int relativeEnd = Math.max(relativeStart, cell.charEnd() - clause.start());
            if (relativeEnd > clause.text().length()) {
                relativeStart = 0;
                relativeEnd = clause.text().length();
            }
            String quote = clause.text().substring(relativeStart, relativeEnd);
            if (cell.numberValue().compareTo(limit) > 0) {
                hits.add(new Hit(clause, CheckStatus.RISK, evidence(clause, relativeStart, relativeEnd, quote)));
            } else {
                hits.add(new Hit(clause, CheckStatus.PASS, null));
            }
        }
        return hits;
    }

    /** 没有单元格记缺失，有单元格记通过。 */
    private static List<Hit> presentHits(List<ContractRepository.Clause> clauses,
                                         List<ContractRepository.Cell> cells) {
        if (cells.isEmpty()) {
            return List.of(new Hit(null, CheckStatus.NOT_FOUND, null));
        }
        ContractRepository.Clause clause = clauseOf(clauses, cells.getFirst().clauseId());
        return List.of(new Hit(clause, CheckStatus.PASS, null));
    }

    /** 大小写金额都在且不相等才记风险。 */
    private static List<Hit> amountHits(List<ContractRepository.Clause> clauses,
                                        List<ContractRepository.Cell> cells) {
        List<ContractRepository.Cell> figures = usable(cells, EntityType.AMOUNT_IN_FIGURES);
        List<ContractRepository.Cell> words = usable(cells, EntityType.AMOUNT_IN_WORDS);
        if (figures.isEmpty() || words.isEmpty()) {
            return List.of();
        }
        for (ContractRepository.Cell figure : figures) {
            for (ContractRepository.Cell word : words) {
                if (figure.numberValue() != null && word.numberValue() != null
                        && figure.numberValue().compareTo(word.numberValue()) != 0) {
                    ContractRepository.Clause clause = clauseOf(clauses, figure.clauseId());
                    return List.of(new Hit(clause, CheckStatus.RISK,
                            evidence(clause, 0, clause.text().length(), clause.text())));
                }
            }
        }
        ContractRepository.Clause clause = clauseOf(clauses, figures.getFirst().clauseId());
        return List.of(new Hit(clause, CheckStatus.PASS, null));
    }

    /** 缺一方记缺失，同一方有两个名称记风险。 */
    private static List<Hit> partyHits(List<ContractRepository.Clause> clauses,
                                       List<ContractRepository.Cell> cells) {
        List<String> partyA = namesOf(cells, PartySide.PARTY_A);
        List<String> partyB = namesOf(cells, PartySide.PARTY_B);
        if (partyA.isEmpty() || partyB.isEmpty()) {
            return List.of(new Hit(null, CheckStatus.NOT_FOUND, null));
        }
        if (distinct(partyA) || distinct(partyB)) {
            ContractRepository.Cell sample = cells.stream()
                    .filter(cell -> cell.entityType() == EntityType.PARTY_NAME)
                    .findFirst().orElseThrow();
            ContractRepository.Clause clause = clauseOf(clauses, sample.clauseId());
            return List.of(new Hit(clause, CheckStatus.RISK,
                    clause == null ? null : evidence(clause, 0, clause.text().length(), clause.text())));
        }
        ContractRepository.Clause clause = clauses.isEmpty() ? null : clauses.getFirst();
        return List.of(new Hit(clause, CheckStatus.PASS, null));
    }

    /** 某一方没有冲突的名称。 */
    private static List<String> namesOf(List<ContractRepository.Cell> cells, PartySide side) {
        List<String> names = new ArrayList<>();
        for (ContractRepository.Cell cell : cells) {
            if (cell.entityType() == EntityType.PARTY_NAME && cell.partySide() == side
                    && cell.status() != EntityCellStatus.CONFLICT && cell.textValue() != null) {
                names.add(cell.textValue());
            }
        }
        return names;
    }

    /** 名称是否出现了两个不同值。 */
    private static boolean distinct(List<String> values) {
        return values.stream().distinct().count() > 1;
    }

    /** 按主键找条款。找不到返回空。 */
    private static ContractRepository.Clause clauseOf(List<ContractRepository.Clause> clauses, long clauseId) {
        for (ContractRepository.Clause clause : clauses) {
            if (clause.id() == clauseId) {
                return clause;
            }
        }
        return null;
    }

    private static EvidenceDto evidence(ContractRepository.Clause clause, int start, int end, String quote) {
        EvidenceDto evidence = new EvidenceDto();
        evidence.setCharStart(clause.start() + start);
        evidence.setCharEnd(clause.start() + end);
        evidence.setQuote(quote);
        return evidence;
    }

    private static int threshold(CheckDefinitionDto check, int fallback) {
        if (check.getPredicate() == null || check.getPredicate().getValue() == null) {
            return fallback;
        }
        return ((Number) check.getPredicate().getValue()).intValue();
    }

    private record Hit(ContractRepository.Clause clause, CheckStatus status, EvidenceDto evidence) {
    }

    private record Outcome(CheckStatus status, int findings, boolean modelMissing) {
    }
}
