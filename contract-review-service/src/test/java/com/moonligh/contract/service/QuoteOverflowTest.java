package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ModelRelation;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 引用超出条款时该对作废，检查记为证据不足。 */
class QuoteOverflowTest {

    @Test
    void quotePastTheClauseBecomesInsufficient() {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        String text = "赔偿不设上限。";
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
                .filter(rule -> rule.getCheckCode().equals("wilful-carveout"))
                .findFirst().orElseThrow();
        CheckJudge judge = new CheckJudge(store, (code, question, body) ->
                new ExampleQuestionVerifier.Verdict(ModelRelation.VIOLATES, 0, body.length() + 2, "超出条款"));
        judge.run(review, store.findDocument(documentId), List.of(check));

        List<FindingItem> findings = store.findFindings(review.getReviewId());
        assertEquals(1, findings.size());
        assertEquals(CheckStatus.INSUFFICIENT_EVIDENCE, findings.getFirst().getStatus());
        assertTrue(findings.stream().noneMatch(item -> item.getStatus() == CheckStatus.RISK));
    }
}
