package com.moonligh.contract.store;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.export.ExportDetail;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.playbook.PlaybookDetail;
import com.moonligh.contract.api.revision.RevisionItem;
import com.moonligh.contract.api.review.CheckSummary;
import com.moonligh.contract.api.review.CoverageItem;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.api.signoff.SignOffResult;
import org.springframework.stereotype.Repository;
import org.springframework.context.annotation.Profile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

@Repository
@Profile("test")
public class InMemoryContractStore implements ContractRepository {
    private final AtomicLong ids = new AtomicLong(1000);
    private final ConcurrentMap<Long, MatterDetail> matters = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, ContractRepository.StoredDocument> documents =
            new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, ContractRepository.Clause> clauses = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, ContractRepository.Cell> cells = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, ContractRepository.ReviewStep> reviewSteps = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, ContractRepository.ReviewJob> reviewJobs = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, SourceAnchorDto> anchors = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, PlaybookDetail> playbooks = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, ReviewDetail> reviews = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, CheckSummary> checkExecutions = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, CoverageItem> coverages = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, FindingItem> findings = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, RevisionItem> revisions = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, SignOffResult> signoffs = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, ExportDetail<?>> exports = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, LegalBasisSnapshotDetail> legalBasisSnapshots = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, LegalBasisSnapshotDetail.ReviewRecord> legalBasisReviews =
            new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Object> jobs = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, String> idempotencyRecords = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Long> checkReviews = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Long> coverageReviews = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Long> findingReviews = new ConcurrentHashMap<>();
    private final ConcurrentMap<Long, Long> revisionReviews = new ConcurrentHashMap<>();
    private final List<String> grants = new ArrayList<>();

    public long nextId() {
        return ids.incrementAndGet();
    }

    public static String playbookKey(String code, int version) {
        return code + ":" + version;
    }

    @Override
    public MatterDetail findMatter(long matterId) { return matters.get(matterId); }
    @Override
    public void saveMatter(MatterDetail matter) { matters.put(matter.getMatterId(), matter); }
    @Override
    public int countDocuments(long matterId) {
        return (int) documents.values().stream()
                .filter(d -> d.upload().getMatterId() == matterId).count();
    }

    @Override
    public List<Long> findDocumentIds(long matterId) {
        List<Long> ids = new ArrayList<>();
        for (ContractRepository.StoredDocument document : documents.values()) {
            Long owner = document.upload().getMatterId();
            if (owner != null && owner.longValue() == matterId && document.upload().getDocumentId() != null) {
                ids.add(document.upload().getDocumentId());
            }
        }
        ids.sort(Long::compareTo);
        return ids;
    }

    @Override
    public void saveGrant(long matterId, String accountId, String actorId) {
        String key = matterId + "\0" + accountId;
        // 同一事项和账号只留一条。
        if (!grants.contains(key)) {
            grants.add(key);
        }
    }

    @Override
    public boolean isGranted(long matterId, String accountId) {
        return grants.contains(matterId + "\0" + accountId);
    }
    @Override
    public int countReviews(long matterId) {
        return (int) reviews.values().stream()
                .filter(r -> r.getMatterId() == matterId).count();
    }
    @Override
    public ContractRepository.StoredDocument findDocument(long documentId) {
        return documents.get(documentId);
    }

    @Override
    public byte[] findOriginalBytes(long documentId) {
        ContractRepository.StoredDocument document = documents.get(documentId);
        return document == null ? new byte[0] : document.originalBytes();
    }
    @Override
    public void saveDocument(ContractRepository.StoredDocument document) {
        documents.put(document.upload().getDocumentId(), document);
        document.detail().getSourceAnchors().forEach(a -> anchors.put(a.getAnchorId(), a));
    }
    public void saveClause(ContractRepository.Clause clause) { clauses.put(clause.id(), clause); }
    @Override
    public ContractRepository.Clause findClause(long clauseId) { return clauses.get(clauseId); }

    @Override
    public void saveCell(ContractRepository.Cell cell) {
        cells.put(cell.id(), cell);
    }

    @Override
    public List<ContractRepository.Cell> findCells(long documentId) {
        return cells.values().stream()
                .filter(cell -> cell.documentId() == documentId)
                .sorted(Comparator.comparingLong(ContractRepository.Cell::id))
                .toList();
    }

    @Override
    public void updateCellStatus(long cellId, com.moonligh.contract.api.enums.EntityCellStatus status) {
        ContractRepository.Cell cell = cells.get(cellId);
        if (cell == null) {
            return;
        }
        cells.put(cellId, cell.withStatus(status));
    }

    /** 记下一条阶段哈希。 */
    @Override
    public void saveReviewStep(ContractRepository.ReviewStep step) {
        reviewSteps.put(step.id(), step);
    }

    /** 按审查读取阶段哈希。 */
    @Override
    public List<ContractRepository.ReviewStep> findReviewSteps(long reviewId) {
        return reviewSteps.values().stream()
                .filter(step -> step.reviewId() == reviewId)
                .sorted(Comparator.comparingLong(ContractRepository.ReviewStep::id))
                .toList();
    }

    /** 记下一条投递。 */
    @Override
    public void saveReviewJob(ContractRepository.ReviewJob job) {
        reviewJobs.put(job.messageKey(), job);
    }

    /** 按幂等键读取投递。没有时为空。 */
    @Override
    public ContractRepository.ReviewJob findReviewJob(String messageKey) {
        return reviewJobs.get(messageKey);
    }

    /** 原状态相符才改投递状态。 */
    @Override
    public boolean updateReviewJobStatus(String messageKey,
                                         com.moonligh.contract.api.enums.ReviewJobStatus expected,
                                         com.moonligh.contract.api.enums.ReviewJobStatus status) {
        ContractRepository.ReviewJob job = reviewJobs.get(messageKey);
        if (job == null || job.status() != expected) {
            return false;
        }
        reviewJobs.put(messageKey, new ContractRepository.ReviewJob(
                job.id(), job.reviewId(), job.stage(), job.inputSha256(), job.messageKey(), status,
                job.attemptCount(), job.nextAttemptAt(), job.lastError()));
        return true;
    }

    /** 到点且仍待投递的任务。 */
    @Override
    public java.util.List<ContractRepository.ReviewJob> findDueReviewJobs(java.time.LocalDateTime now, int limit) {
        return reviewJobs.values().stream()
                .filter(job -> job.status() == com.moonligh.contract.api.enums.ReviewJobStatus.PENDING)
                .filter(job -> job.nextAttemptAt() == null || !job.nextAttemptAt().isAfter(now))
                .sorted(java.util.Comparator.comparingLong(ContractRepository.ReviewJob::id))
                .limit(Math.max(limit, 0))
                .toList();
    }

    /** 记下一次投递尝试。状态不符则不改。 */
    @Override
    public boolean recordReviewJobAttempt(String messageKey,
                                          com.moonligh.contract.api.enums.ReviewJobStatus expected,
                                          com.moonligh.contract.api.enums.ReviewJobStatus status,
                                          int attemptCount, java.time.LocalDateTime nextAttemptAt, String lastError) {
        ContractRepository.ReviewJob job = reviewJobs.get(messageKey);
        if (job == null || job.status() != expected) {
            return false;
        }
        reviewJobs.put(messageKey, new ContractRepository.ReviewJob(
                job.id(), job.reviewId(), job.stage(), job.inputSha256(), job.messageKey(), status,
                attemptCount, nextAttemptAt, lastError));
        return true;
    }
    @Override
    public PlaybookDetail findPlaybook(String code, int version) {
        return playbooks.get(playbookKey(code, version));
    }
    @Override
    public List<PlaybookDetail> findPlaybooks() { return List.copyOf(playbooks.values()); }
    @Override
    public void savePlaybook(PlaybookDetail playbook) {
        playbooks.put(playbookKey(playbook.getPlaybookCode(), playbook.getVersion()), playbook);
    }
    @Override
    public ReviewDetail findReview(long reviewId) { return reviews.get(reviewId); }
    @Override
    public List<ReviewDetail> findReviews() { return List.copyOf(reviews.values()); }
    @Override
    public void saveReview(ReviewDetail review) { reviews.put(review.getReviewId(), review); }
    @Override
    public List<CheckSummary> findChecks(long reviewId) {
        return checkExecutions.values().stream()
                .filter(c -> checkReviews.getOrDefault(c.getCheckExecutionId(), -1L) == reviewId)
                .toList();
    }
    @Override
    public void saveCheck(long reviewId, CheckSummary check) {
        checkExecutions.put(check.getCheckExecutionId(), check);
        checkReviews.put(check.getCheckExecutionId(), reviewId);
    }
    @Override
    public List<CoverageItem> findCoverage(long reviewId) {
        return coverages.entrySet().stream()
                .filter(e -> coverageReviews.getOrDefault(e.getKey(), -1L) == reviewId)
                .map(java.util.Map.Entry::getValue).toList();
    }
    @Override
    public void saveCoverage(long reviewId, CoverageItem coverage) {
        // 同一检查、同一条款已有行时改状态，不另插一行。
        Long matched = null;
        for (var entry : coverages.entrySet()) {
            CoverageItem existing = entry.getValue();
            if (coverageReviews.getOrDefault(entry.getKey(), -1L) == reviewId
                    && existing.getCheckExecutionId() != null
                    && existing.getCheckExecutionId().equals(coverage.getCheckExecutionId())
                    && existing.getClauseId() != null
                    && existing.getClauseId().equals(coverage.getClauseId())) {
                matched = entry.getKey();
                break;
            }
        }
        if (matched != null) {
            coverages.put(matched, coverage);
            return;
        }
        long id = nextId();
        coverages.put(id, coverage);
        coverageReviews.put(id, reviewId);
    }
    @Override
    public List<FindingItem> findFindings(long reviewId) {
        return findings.values().stream()
                .filter(f -> findingReviews.getOrDefault(f.getFindingId(), -1L) == reviewId)
                .toList();
    }
    @Override
    public void saveFinding(long reviewId, long checkExecutionId, FindingItem finding) {
        findings.put(finding.getFindingId(), finding);
        findingReviews.put(finding.getFindingId(), reviewId);
    }
    @Override
    public List<RevisionItem> findRevisions(long reviewId) {
        return revisions.values().stream()
                .filter(r -> revisionReviews.getOrDefault(r.getRevisionId(), -1L) == reviewId)
                .toList();
    }
    @Override
    public void saveRevision(long reviewId, RevisionItem revision) {
        revisions.put(revision.getRevisionId(), revision);
        revisionReviews.put(revision.getRevisionId(), reviewId);
    }
    @Override
    public void saveSignoff(String reviewerId, SignOffResult signoff) {
        signoffs.put(signoff.getSignOffId(), signoff);
    }
    @Override
    public void saveExport(ExportDetail<?> export) { exports.put(export.getExportId(), export); }
    @Override
    public ExportDetail<?> findExport(long exportId) { return exports.get(exportId); }
    @Override
    public LegalBasisSnapshotDetail findLegalBasis(long snapshotId) {
        return legalBasisSnapshots.get(snapshotId);
    }
    @Override
    public List<LegalBasisSnapshotDetail> findLegalBases() {
        return List.copyOf(legalBasisSnapshots.values());
    }
    @Override
    public void saveLegalBasis(LegalBasisSnapshotDetail detail) {
        legalBasisSnapshots.put(detail.getSnapshotId(), detail);
    }
    @Override
    public void saveLegalBasisReview(long snapshotId,
                                     LegalBasisSnapshotDetail.ReviewRecord record) {
        legalBasisReviews.put(nextId(), record);
    }
}
