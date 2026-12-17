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

/** 一百到九百九十九的中文序号按读法进入规范文本。 */
class HundredNumberingTest {

    @Test
    void hundredAndHundredOne() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx(100, "总则", "价款"));
        String canonical = stored.canonicalText();
        assertTrue(canonical.contains("一百 总则"));
        assertTrue(canonical.contains("一百零一 价款"));
        assertTrue(canonical.contains("正文无编号。"));
        assertFalse(canonical.contains("一百零二 正文无编号。"));
        int at = canonical.indexOf("一百");
        assertEquals("一百", DocumentService.sourceText(stored.detail().getSourceAnchors(), at, at + 2));
    }

    @Test
    void hundredTenAndTwoHundred() throws IOException {
        assertTrue(upload(docx(110, "总则")).canonicalText().contains("一百一十 总则"));
        assertFalse(upload(docx(110, "总则")).canonicalText().contains("一百十 总则"));
        assertTrue(upload(docx(200, "总则")).canonicalText().contains("二百 总则"));
    }

    @Test
    void thousandIsReadInChinese() throws IOException {
        String canonical = upload(docx(1000, "总则")).canonicalText();
        assertTrue(canonical.contains("一千 总则"));
        assertFalse(canonical.contains("1000 总则"));
    }

    private static byte[] docx(int start, String... texts) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
            abstractNum.setAbstractNumId(BigInteger.ZERO);
            CTLvl level = abstractNum.addNewLvl();
            level.setIlvl(BigInteger.ZERO);
            level.addNewStart().setVal(BigInteger.valueOf(start));
            level.addNewNumFmt().setVal(STNumberFormat.CHINESE_COUNTING);
            level.addNewLvlText().setVal("%1");
            XWPFNumbering numbering = document.createNumbering();
            BigInteger numId = numbering.addNum(numbering.addAbstractNum(new XWPFAbstractNum(abstractNum)));
            for (String text : texts) {
                XWPFParagraph paragraph = document.createParagraph();
                paragraph.setNumID(numId);
                paragraph.setNumILvl(BigInteger.ZERO);
                paragraph.createRun().setText(text);
            }
            document.createParagraph().createRun().setText("正文无编号。");
            document.write(out);
            return out.toByteArray();
        }
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("一百序号");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-hundred");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-hundred", DocumentRole.MAIN,
                new MockMultipartFile("file", "hundred.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
