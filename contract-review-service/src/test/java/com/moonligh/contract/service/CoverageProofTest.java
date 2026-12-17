package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ClauseExecutionStatus;
import com.moonligh.contract.api.enums.CoverageStatus;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.CoverageFilter;
import com.moonligh.contract.api.review.CoverageItem;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 全文检查先待检查再已检查；覆盖不齐时不得输出缺失。 */
class CoverageProofTest {

    @Test
    void pendingOrFailedCoverageDoesNotProveAbsence() {
        CoverageItem pending = row(ClauseExecutionStatus.PENDING);
        CoverageItem failed = row(ClauseExecutionStatus.FAILED);
        CoverageItem checked = row(ClauseExecutionStatus.CHECKED);
        CoverageItem filtered = row(ClauseExecutionStatus.FILTERED);
        CoverageFilter filter = new CoverageFilter();
        filter.setFilterVersion(1);
        filter.setReason("不适用");
        filtered.setFilter(filter);
        assertFalse(CheckJudge.absenceProven(1, List.of(pending)));
        assertFalse(CheckJudge.absenceProven(1, List.of(failed)));
        assertFalse(CheckJudge.absenceProven(2, List.of(checked)));
        assertTrue(CheckJudge.absenceProven(1, List.of(checked)));
        assertTrue(CheckJudge.absenceProven(1, List.of(filtered)));
    }

    @Test
    void fullScanEndsCheckedAndMissingStaysWhenEveryClauseWasRead() {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        String text = "见附件。";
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
                .filter(rule -> rule.getCheckCode().equals("party-name-stable"))
                .findFirst().orElseThrow();
        new CheckJudge(store).run(review, store.findDocument(documentId), List.of(check));

        List<CoverageItem> coverage = store.findCoverage(review.getReviewId());
        assertEquals(1, coverage.size());
        assertEquals(ClauseExecutionStatus.CHECKED, coverage.getFirst().getExecutionStatus());
        List<FindingItem> findings = store.findFindings(review.getReviewId());
        assertEquals(1, findings.size());
        assertEquals(CheckStatus.NOT_FOUND, findings.getFirst().getStatus());
        assertEquals(CoverageStatus.COMPLETE, store.findChecks(review.getReviewId()).getFirst().getCoverageStatus());
    }

    private static CoverageItem row(ClauseExecutionStatus status) {
        CoverageItem item = new CoverageItem();
        item.setExecutionStatus(status);
        return item;
    }
}
