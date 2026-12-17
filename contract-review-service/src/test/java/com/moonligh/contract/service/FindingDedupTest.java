package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.EntityValueType;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** 同一条款两段不同区间都保留；重放不另插一行。 */
class FindingDedupTest {

    @Test
    void sameClauseDifferentRangesBothStayAndReplayDoesNotDuplicate() {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        String text = "付款九十日，另付九十。";
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", text, 0, text.length());
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, text, List.of(clause.id())));
        store.saveClause(clause);
        store.saveCell(cell(store, documentId, clause.id(), "九十日", 2, 5));
        store.saveCell(cell(store, documentId, clause.id(), "九十", 8, 10));
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        store.saveReview(review);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("payment-days"))
                .findFirst().orElseThrow();
        CheckJudge judge = new CheckJudge(store);
        judge.run(review, store.findDocument(documentId), List.of(check));
        judge.run(review, store.findDocument(documentId), List.of(check));

        List<FindingItem> risks = store.findFindings(review.getReviewId()).stream()
                .filter(item -> item.getStatus() == CheckStatus.RISK)
                .toList();
        assertEquals(2, risks.size());
        assertNotEquals(risks.get(0).getEvidence().getCharEnd(), risks.get(1).getEvidence().getCharEnd());
    }

    private static ContractRepository.Cell cell(InMemoryContractStore store, long documentId, long clauseId,
                                                String raw, int start, int end) {
        return new ContractRepository.Cell(store.nextId(), documentId, clauseId,
                EntityType.PAYMENT_PERIOD_DAYS, EntitySource.PARSER, EntityCellStatus.SINGLE_SOURCE,
                EntityValueType.NUMBER, null, new BigDecimal("90"), null, null, raw, start, end);
    }
}
