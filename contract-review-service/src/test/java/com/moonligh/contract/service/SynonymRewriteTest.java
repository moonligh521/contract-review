package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 货款按价款的同义写法核验，不能记成合同没有价款。 */
class SynonymRewriteTest {

    @Test
    void paymentSynonymWithCurrencyTaxAndNodePasses() throws IOException {
        String text = new String(SynonymRewriteTest.class.getResourceAsStream("/golden/sale/synonym.txt").readAllBytes(),
                StandardCharsets.UTF_8).trim();
        Run run = run(text);
        assertEquals(CheckStatus.PASS, run.store.findChecks(run.reviewId).getFirst().getStatus());
        assertTrue(run.findings.stream().noneMatch(item -> item.getStatus() == CheckStatus.NOT_FOUND));
    }

    @Test
    void paymentSynonymMissingTaxIsRisk() {
        String text = "货款为100元。";
        Run run = run(text);
        assertEquals(1, run.findings.size());
        assertEquals(CheckStatus.RISK, run.findings.getFirst().getStatus());
        assertEquals(text, run.findings.getFirst().getEvidence().getQuote());
    }

    @Test
    void unrelatedClauseStaysMissing() {
        Run run = run("见附件。");
        assertEquals(1, run.findings.size());
        assertEquals(CheckStatus.NOT_FOUND, run.findings.getFirst().getStatus());
    }

    private static Run run(String text) {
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
                .filter(rule -> "price-and-tax".equals(rule.getCheckCode()))
                .findFirst().orElseThrow();
        new CheckJudge(store).run(review, store.findDocument(documentId), List.of(check));
        return new Run(store, review.getReviewId(), store.findFindings(review.getReviewId()));
    }

    private record Run(InMemoryContractStore store, long reviewId, List<FindingItem> findings) {
    }
}
