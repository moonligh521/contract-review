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

import java.util.List;

public interface ContractRepository {
    long nextId();

    MatterDetail findMatter(long matterId);
    void saveMatter(MatterDetail matter);
    int countDocuments(long matterId);
    int countReviews(long matterId);

    StoredDocument findDocument(long documentId);
    void saveDocument(StoredDocument document);
    void saveClause(Clause clause);
    Clause findClause(long clauseId);

    PlaybookDetail findPlaybook(String code, int version);
    List<PlaybookDetail> findPlaybooks();
    void savePlaybook(PlaybookDetail playbook);

    ReviewDetail findReview(long reviewId);
    List<ReviewDetail> findReviews();
    void saveReview(ReviewDetail review);

    List<CheckSummary> findChecks(long reviewId);
    void saveCheck(long reviewId, CheckSummary check);
    List<CoverageItem> findCoverage(long reviewId);
    void saveCoverage(long reviewId, CoverageItem coverage);
    List<FindingItem> findFindings(long reviewId);
    void saveFinding(long reviewId, long checkExecutionId, FindingItem finding);
    List<RevisionItem> findRevisions(long reviewId);
    void saveRevision(long reviewId, RevisionItem revision);

    void saveSignoff(String reviewerId, SignOffResult signoff);
    void saveExport(ExportDetail<?> export);
    ExportDetail<?> findExport(long exportId);

    LegalBasisSnapshotDetail findLegalBasis(long snapshotId);
    List<LegalBasisSnapshotDetail> findLegalBases();
    void saveLegalBasis(LegalBasisSnapshotDetail detail);
    void saveLegalBasisReview(long snapshotId, LegalBasisSnapshotDetail.ReviewRecord record);

    record StoredDocument(DocumentUpload upload, DocumentDetail detail, byte[] originalBytes,
                          String canonicalText, List<Long> clauseIds) {
        public StoredDocument {
            originalBytes = originalBytes.clone();
            clauseIds = List.copyOf(clauseIds);
        }
    }

    record Clause(long id, long documentId, String code, String text, int start, int end) {
    }
}
