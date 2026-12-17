package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 正文里的表格留在前后段落之间。 */
class BodyOrderTest {

    @Test
    void tableBetweenParagraphsStaysInPlace() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("第一条 总则。");
            document.createTable(1, 1).getRow(0).getCell(0).setText("付款期限为九十日。");
            document.createParagraph().createRun().setText("第二条 争议。");
            document.write(out);
            raw = out.toByteArray();
        }
        ContractRepository.StoredDocument stored = upload(raw);
        String canonical = stored.canonicalText();
        int payment = canonical.indexOf("付款期限为九十日。");
        int second = canonical.indexOf("第二条 争议。");
        assertTrue(payment >= 0 && payment < second);
        int quote = canonical.indexOf("九十日");
        assertEquals("九十日", DocumentService.sourceText(stored.detail().getSourceAnchors(), quote, quote + 3));
    }

    @Test
    void emptyTableDoesNotReorder() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("第一条 总则。");
            document.createTable(1, 1);
            document.createParagraph().createRun().setText("第二条 争议。");
            document.write(out);
            raw = out.toByteArray();
        }
        String canonical = upload(raw).canonicalText();
        assertTrue(canonical.indexOf("第一条 总则。") < canonical.indexOf("第二条 争议。"));
        assertTrue(!canonical.contains("\n\n"));
    }

    @Test
    void tableAtEndStaysLast() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("第一条 总则。");
            document.createTable(1, 1).getRow(0).getCell(0).setText("付款期限为九十日。");
            document.write(out);
            raw = out.toByteArray();
        }
        String canonical = upload(raw).canonicalText();
        assertTrue(canonical.indexOf("第一条 总则。") < canonical.indexOf("付款期限为九十日。"));
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("正文顺序");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-order");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-order", DocumentRole.MAIN,
                new MockMultipartFile("file", "order.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
