package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ClauseExecutionStatus;
import com.moonligh.contract.api.enums.ModelRelation;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.CoverageItem;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 普通检索没有候选不是缺失；全文都不是本条时，只有必查项才是缺失。 */
class RetrievalCoverageTest {

    @Test
    void retrievalWithNoCandidateIsInsufficientNotMissing() {
        Run run = run("termination-cure", "见附件。");
        assertEquals(1, run.findings.size());
        assertEquals(CheckStatus.INSUFFICIENT_EVIDENCE, run.findings.getFirst().getStatus());
        assertTrue(run.findings.stream().noneMatch(item -> item.getStatus() == CheckStatus.NOT_FOUND));
        assertCheckedNotThis(run.coverage.getFirst());
    }

    @Test
    void requiredFullScanOfUnrelatedClausesIsNotFound() {
        Run run = run("liability-cap", "见附件。");
        assertEquals(1, run.findings.size());
        assertEquals(CheckStatus.NOT_FOUND, run.findings.getFirst().getStatus());
        assertCheckedNotThis(run.coverage.getFirst());
    }

    @Test
    void optionalFullScanOfUnrelatedClausesPasses() {
        Run run = run("wilful-carveout", "见附件。");
        assertTrue(run.findings.isEmpty());
        assertEquals(CheckStatus.PASS, run.store.findChecks(run.reviewId).getFirst().getStatus());
        assertCheckedNotThis(run.coverage.getFirst());
    }

    private static void assertCheckedNotThis(CoverageItem coverage) {
        assertEquals(ClauseExecutionStatus.CHECKED, coverage.getExecutionStatus());
        assertEquals(ModelRelation.NOT_THIS_CLAUSE, coverage.getModelRelation());
    }

    private static Run run(String checkCode, String text) {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", text, 0, text.length());
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, text, List.of(clause.id())));
        store.saveClause(clause);
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        store.saveReview(review);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals(checkCode))
                .findFirst().orElseThrow();
        new CheckJudge(store).run(review, store.findDocument(documentId), List.of(check));
        return new Run(store, review.getReviewId(),
                store.findFindings(review.getReviewId()), store.findCoverage(review.getReviewId()));
    }

    private record Run(InMemoryContractStore store, long reviewId, List<FindingItem> findings,
                       List<CoverageItem> coverage) {
    }
}
