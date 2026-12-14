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
    public int countReviews(long matterId) {
        return (int) reviews.values().stream()
                .filter(r -> r.getMatterId() == matterId).count();
    }
    @Override
    public ContractRepository.StoredDocument findDocument(long documentId) {
        return documents.get(documentId);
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
