package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 货款和价款一样抽出金额。没有金额时不记价款。 */
class GoodsPriceExtractTest {

    @Test
    void goodsPaymentExtractsPriceInFen() {
        List<ContractRepository.Cell> cells = prices("货款为100元。");
        assertEquals(1, cells.size());
        assertEquals(0, new BigDecimal("10000").compareTo(cells.getFirst().numberValue()));
    }

    @Test
    void goodsWithoutAmountStaysEmpty() {
        assertTrue(prices("支付货款。").isEmpty());
    }

    private static List<ContractRepository.Cell> prices(String text) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        MatterDetail matter = new MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("货款");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-goods");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-goods", DocumentRole.MAIN,
                new MockMultipartFile("file", "goods.txt", "text/plain", text.getBytes(StandardCharsets.UTF_8)));
        return store.findCells(uploaded.getDocumentId()).stream()
                .filter(cell -> cell.entityType() == EntityType.PRICE_AMOUNT)
                .toList();
    }
}
