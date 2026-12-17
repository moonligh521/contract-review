package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.LiabilityCapBasis;
import com.moonligh.contract.api.enums.PartySide;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityCellExtractTest {

    private static final String ACCOUNT = "acct-cell";

    private InMemoryContractStore store;
    private DocumentService documents;
    private long matterId;

    @BeforeEach
    void setUp() {
        store = new InMemoryContractStore();
        matterId = store.nextId();
        MatterDetail matter = new MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("单元格验收");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy(ACCOUNT);
        store.saveMatter(matter);
        documents = new DocumentService(store);
    }

    @Test
    void paymentDaysOnlyFromPaymentClauses() {
        byte[] raw = """
                付款期限为九十日，另有三十日。

                验收期限为五日。

                支付货款。
                """.stripIndent().getBytes(StandardCharsets.UTF_8);
        var upload = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", "sale.txt", "text/plain", raw));
        List<ContractRepository.Cell> cells = store.findCells(upload.getDocumentId()).stream()
                .filter(cell -> cell.entityType() == EntityType.PAYMENT_PERIOD_DAYS)
                .toList();
        List<ContractRepository.Clause> clauses = uploadClauseList(upload.getDocumentId());

        assertEquals(2, cells.size());
        assertEquals(0, new BigDecimal("90").compareTo(cells.get(0).numberValue()));
        assertEquals(0, new BigDecimal("30").compareTo(cells.get(1).numberValue()));
        assertEquals(clauses.get(0).id(), cells.get(0).clauseId());
        assertEquals(clauses.get(0).id(), cells.get(1).clauseId());
        assertTrue(cells.stream().noneMatch(cell -> cell.clauseId() == clauses.get(1).id()));
        assertTrue(cells.stream().noneMatch(cell -> cell.clauseId() == clauses.get(2).id()));
    }

    @Test
    void acceptanceAndCureStayInTheirClauses() {
        byte[] raw = """
                验收异议期限为七日。

                解除前催告十五日。

                付款期限为三日。
                """.stripIndent().getBytes(StandardCharsets.UTF_8);
        var upload = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", "sale.txt", "text/plain", raw));
        List<ContractRepository.Clause> clauses = uploadClauseList(upload.getDocumentId());
        List<ContractRepository.Cell> cells = store.findCells(upload.getDocumentId());

        ContractRepository.Cell acceptance = one(cells, EntityType.ACCEPTANCE_PERIOD_DAYS);
        ContractRepository.Cell cure = one(cells, EntityType.CURE_PERIOD_DAYS);
        assertEquals(0, new BigDecimal("7").compareTo(acceptance.numberValue()));
        assertEquals(clauses.get(0).id(), acceptance.clauseId());
        assertEquals(0, new BigDecimal("15").compareTo(cure.numberValue()));
        assertEquals(clauses.get(1).id(), cure.clauseId());
        assertTrue(cells.stream().noneMatch(cell -> cell.entityType() == EntityType.ACCEPTANCE_PERIOD_DAYS
                && cell.clauseId() != clauses.get(0).id()));
        assertTrue(cells.stream().noneMatch(cell -> cell.entityType() == EntityType.CURE_PERIOD_DAYS
                && cell.clauseId() != clauses.get(1).id()));
    }

    @Test
    void normalizesMoneyNamesAndDamages() {
        byte[] raw = """
                甲方： 甲 公司。

                乙方：乙公司。

                单价为100元，人民币一百元。

                日违约金为万分之五。

                出卖人赔偿责任不超过已付价款。

                提交某市人民法院。
                """.stripIndent().getBytes(StandardCharsets.UTF_8);
        var upload = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", "sale.txt", "text/plain", raw));
        List<ContractRepository.Cell> cells = store.findCells(upload.getDocumentId());

        ContractRepository.Cell partyA = cells.stream()
                .filter(cell -> cell.entityType() == EntityType.PARTY_NAME && cell.partySide() == PartySide.PARTY_A)
                .findFirst().orElseThrow();
        ContractRepository.Cell partyB = cells.stream()
                .filter(cell -> cell.entityType() == EntityType.PARTY_NAME && cell.partySide() == PartySide.PARTY_B)
                .findFirst().orElseThrow();
        assertEquals("甲公司", partyA.textValue());
        assertEquals("乙公司", partyB.textValue());
        assertEquals(0, new BigDecimal("10000").compareTo(one(cells, EntityType.PRICE_AMOUNT).numberValue()));
        assertEquals("CNY", one(cells, EntityType.PRICE_AMOUNT).textValue());
        assertEquals(0, new BigDecimal("10000").compareTo(one(cells, EntityType.AMOUNT_IN_FIGURES).numberValue()));
        assertEquals(0, new BigDecimal("10000").compareTo(one(cells, EntityType.AMOUNT_IN_WORDS).numberValue()));
        assertEquals(0, new BigDecimal("5").compareTo(one(cells, EntityType.DELAY_DAMAGES_DAILY_PER_10000).numberValue()));
        assertEquals(LiabilityCapBasis.CONTRACT_PRICE, one(cells, EntityType.LIABILITY_CAP_BASIS).liabilityCapBasis());
        assertEquals("提交某市人民法院", one(cells, EntityType.DISPUTE_FORUM).textValue());
    }

    private static ContractRepository.Cell one(List<ContractRepository.Cell> cells, EntityType type) {
        return cells.stream().filter(cell -> cell.entityType() == type).findFirst().orElseThrow();
    }

    private List<ContractRepository.Clause> uploadClauseList(long documentId) {
        ContractRepository.StoredDocument stored = store.findDocument(documentId);
        return stored.clauseIds().stream().map(store::findClause).toList();
    }
}
