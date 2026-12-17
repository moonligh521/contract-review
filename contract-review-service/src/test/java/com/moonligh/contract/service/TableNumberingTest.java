package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFAbstractNum;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFNumbering;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTLvl;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 表格单元格里的十进制编号进入规范文本，并能复原。 */
class TableNumberingTest {

    @Test
    void cellNumberingIsInCanonicalAndRestores() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx());
        String canonical = stored.canonicalText();
        assertTrue(canonical.contains("1 单价一百。"));
        assertTrue(canonical.contains("2 含税。"));
        assertTrue(canonical.contains("正文无编号。"));
        assertFalse(canonical.contains("3 正文无编号。"));
        int at = canonical.indexOf("1 单价一百。");
        assertEquals("1", DocumentService.sourceText(stored.detail().getSourceAnchors(), at, at + 1));
    }

    private static byte[] docx() throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("见正文。");
            CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
            abstractNum.setAbstractNumId(BigInteger.ZERO);
            CTLvl level = abstractNum.addNewLvl();
            level.setIlvl(BigInteger.ZERO);
            level.addNewStart().setVal(BigInteger.ONE);
            level.addNewNumFmt().setVal(STNumberFormat.DECIMAL);
            level.addNewLvlText().setVal("%1");
            XWPFNumbering numbering = document.createNumbering();
            BigInteger numId = numbering.addNum(numbering.addAbstractNum(new XWPFAbstractNum(abstractNum)));
            var row = document.createTable(1, 3).getRow(0);
            numbered(row.getCell(0).getParagraphs().get(0), numId, "单价一百。");
            numbered(row.getCell(1).getParagraphs().get(0), numId, "含税。");
            row.getCell(2).getParagraphs().get(0).createRun().setText("正文无编号。");
            document.write(out);
            return out.toByteArray();
        }
    }

    private static void numbered(XWPFParagraph paragraph, BigInteger numId, String text) {
        paragraph.setNumID(numId);
        paragraph.setNumILvl(BigInteger.ZERO);
        paragraph.createRun().setText(text);
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("表格编号");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-table-number");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-table-number", DocumentRole.MAIN,
                new MockMultipartFile("file", "table-number.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
