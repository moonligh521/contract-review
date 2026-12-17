package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.EntityValueType;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 同一事项的两份文档，金额、期限和定义不一致时要留下风险。 */
class CrossDocumentTest {

    @Test
    void paymentDaysDifferAcrossDocuments() {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        long mainId = document(store, matterId, "付款期限为三十日。价款为100元。",
                new BigDecimal("30"), new BigDecimal("10000"));
        document(store, matterId, "付款期限为九十日。价款为100元。",
                new BigDecimal("90"), new BigDecimal("10000"));
        List<FindingItem> findings = judge(store, matterId, mainId);
        assertEquals(1, findings.stream().filter(item -> "cross-payment-days".equals(item.getCheckCode())).count());
        assertTrue(findings.stream().noneMatch(item -> "cross-price".equals(item.getCheckCode())));
        FindingItem payment = findings.stream()
                .filter(item -> "cross-payment-days".equals(item.getCheckCode()))
                .findFirst().orElseThrow();
        assertEquals(2, payment.getEvidences().size());
        assertTrue(payment.getEvidences().get(0).getQuote().contains("三十日"));
        assertTrue(payment.getEvidences().get(1).getQuote().contains("九十日"));
        assertTrue(payment.getEvidences().stream().noneMatch(side ->
                side.getQuote().contains("三十日") && side.getQuote().contains("九十日")));
    }

    @Test
    void definitionConflict() {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        long mainId = textDocument(store, matterId, "货物是指钢材。");
        textDocument(store, matterId, "货物是指木材。");
        List<FindingItem> findings = judge(store, matterId, mainId);
        assertEquals(1, findings.stream().filter(item -> "cross-definition".equals(item.getCheckCode())).count());
        FindingItem definition = findings.stream()
                .filter(item -> "cross-definition".equals(item.getCheckCode()))
                .findFirst().orElseThrow();
        assertEquals(2, definition.getEvidences().size());
        assertTrue(definition.getEvidences().get(0).getQuote().contains("钢材"));
        assertTrue(definition.getEvidences().get(1).getQuote().contains("木材"));

        InMemoryContractStore same = new InMemoryContractStore();
        long sameMatter = same.nextId();
        long sameMain = textDocument(same, sameMatter, "货物是指钢材。");
        textDocument(same, sameMatter, "货物是指钢材。");
        assertTrue(judge(same, sameMatter, sameMain).stream()
                .noneMatch(item -> "cross-definition".equals(item.getCheckCode())));
    }

    private static long textDocument(InMemoryContractStore store, long matterId, String text) {
        long documentId = store.nextId();
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", text, 0, text.length());
        store.saveClause(clause);
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        upload.setMatterId(matterId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, text, List.of(clause.id())));
        return documentId;
    }

    private static List<FindingItem> judge(InMemoryContractStore store, long matterId, long documentId) {
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        review.setMatterId(matterId);
        review.setDocumentId(documentId);
        store.saveReview(review);
        new CheckJudge(store).run(review, store.findDocument(documentId), List.of());
        return store.findFindings(review.getReviewId());
    }

    private static long document(InMemoryContractStore store, long matterId, String text,
                                 BigDecimal days, BigDecimal priceFen) {
        long documentId = store.nextId();
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", text, 0, text.length());
        store.saveClause(clause);
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        upload.setMatterId(matterId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, text, List.of(clause.id())));
        store.saveCell(cell(store, clause, EntityType.PAYMENT_PERIOD_DAYS, days, "付款期限"));
        store.saveCell(cell(store, clause, EntityType.PRICE_AMOUNT, priceFen, "价款"));
        return documentId;
    }

    private static ContractRepository.Cell cell(InMemoryContractStore store, ContractRepository.Clause clause,
                                                EntityType type, BigDecimal number, String raw) {
        return new ContractRepository.Cell(store.nextId(), clause.documentId(), clause.id(), type,
                EntitySource.PARSER, EntityCellStatus.SINGLE_SOURCE, EntityValueType.NUMBER,
                null, number, null, null, raw, clause.start(), clause.end());
    }
}
