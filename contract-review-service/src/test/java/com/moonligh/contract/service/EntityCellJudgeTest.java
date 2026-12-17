package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.EntityValueType;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.PartySide;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityCellJudgeTest {

    private InMemoryContractStore store;
    private CheckJudge judge;

    @BeforeEach
    void setUp() {
        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
    }

    @Test
    void thresholdsAndAmountWords() {
        long documentId = store.nextId();
        ContractRepository.Clause clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);

        cell(clause, EntityType.PAYMENT_PERIOD_DAYS, new BigDecimal("90"), null, null, EntitySource.PARSER);
        assertEquals(CheckStatus.RISK, run("payment-days", documentId).getStatus());

        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
        documentId = store.nextId();
        clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        cell(clause, EntityType.PAYMENT_PERIOD_DAYS, new BigDecimal("30"), null, null, EntitySource.PARSER);
        assertTrue(run("payment-days", documentId) == null);

        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
        documentId = store.nextId();
        clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        assertEquals(CheckStatus.NOT_FOUND, run("payment-days", documentId).getStatus());

        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
        documentId = store.nextId();
        clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        assertTrue(run("delay-damages", documentId) == null);
        cell(clause, EntityType.DELAY_DAMAGES_DAILY_PER_10000, new BigDecimal("6"), null, null, EntitySource.PARSER);
        assertEquals(CheckStatus.RISK, run("delay-damages", documentId).getStatus());

        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
        documentId = store.nextId();
        clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        assertEquals(CheckStatus.NOT_FOUND, run("dispute-forum", documentId).getStatus());
        cell(clause, EntityType.DISPUTE_FORUM, null, "某市人民法院", null, EntitySource.PARSER);
        assertTrue(freshFindings("dispute-forum", documentId).isEmpty());

        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
        documentId = store.nextId();
        clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        cell(clause, EntityType.PARTY_NAME, null, "甲公司", PartySide.PARTY_A, EntitySource.PARSER);
        assertEquals(CheckStatus.NOT_FOUND, run("party-name-stable", documentId).getStatus());

        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
        documentId = store.nextId();
        clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        cell(clause, EntityType.PARTY_NAME, null, "甲公司", PartySide.PARTY_A, EntitySource.PARSER);
        cell(clause, EntityType.PARTY_NAME, null, "甲一公司", PartySide.PARTY_A, EntitySource.PARSER);
        cell(clause, EntityType.PARTY_NAME, null, "乙公司", PartySide.PARTY_B, EntitySource.PARSER);
        assertEquals(CheckStatus.RISK, run("party-name-stable", documentId).getStatus());

        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
        documentId = store.nextId();
        clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        cell(clause, EntityType.AMOUNT_IN_FIGURES, new BigDecimal("10000"), null, null, EntitySource.PARSER);
        cell(clause, EntityType.AMOUNT_IN_WORDS, new BigDecimal("20000"), null, null, EntitySource.PARSER);
        assertEquals(CheckStatus.RISK, run("amount-words", documentId).getStatus());

        store = new InMemoryContractStore();
        judge = new CheckJudge(store);
        documentId = store.nextId();
        clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        cell(clause, EntityType.AMOUNT_IN_FIGURES, new BigDecimal("10000"), null, null, EntitySource.PARSER);
        assertTrue(run("amount-words", documentId) == null);
    }

    @Test
    void conflictBecomesInsufficient() {
        long documentId = store.nextId();
        ContractRepository.Clause clause = clause(documentId, "见附件。");
        saveDocument(documentId, clause);
        cell(clause, EntityType.PAYMENT_PERIOD_DAYS, new BigDecimal("90"), null, null, EntitySource.PARSER);
        cell(clause, EntityType.PAYMENT_PERIOD_DAYS, new BigDecimal("30"), null, null, EntitySource.MODEL);
        FindingItem finding = run("payment-days", documentId);
        assertEquals(CheckStatus.INSUFFICIENT_EVIDENCE, finding.getStatus());
        assertEquals(FindingAction.COMMENT, finding.getAction());
        assertTrue(store.findCells(documentId).stream()
                .allMatch(item -> item.status() == EntityCellStatus.CONFLICT));
    }

    private FindingItem run(String checkCode, long documentId) {
        List<FindingItem> findings = freshFindings(checkCode, documentId);
        return findings.isEmpty() ? null : findings.getFirst();
    }

    private List<FindingItem> freshFindings(String checkCode, long documentId) {
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        store.saveReview(review);
        ContractRepository.StoredDocument document = store.findDocument(documentId);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals(checkCode))
                .findFirst().orElseThrow();
        judge.run(review, document, List.of(check));
        return store.findFindings(review.getReviewId());
    }

    private void saveDocument(long documentId, ContractRepository.Clause clause) {
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        DocumentDetail detail = new DocumentDetail();
        detail.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, detail, new byte[] {1}, clause.text(), List.of(clause.id())));
        store.saveClause(clause);
    }

    private ContractRepository.Clause clause(long documentId, String text) {
        return new ContractRepository.Clause(store.nextId(), documentId, "c0001", text, 0, text.length());
    }

    private void cell(ContractRepository.Clause clause, EntityType type, BigDecimal number, String text,
                      PartySide side, EntitySource source) {
        EntityValueType valueType = number == null ? EntityValueType.TEXT : EntityValueType.NUMBER;
        store.saveCell(new ContractRepository.Cell(store.nextId(), clause.documentId(), clause.id(), type, source,
                EntityCellStatus.SINGLE_SOURCE, valueType, text, number, null, side,
                text == null ? "" : text, clause.start(), clause.end()));
    }
}
