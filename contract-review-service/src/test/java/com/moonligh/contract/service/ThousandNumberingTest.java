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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 一千到九千九百九十九按读法写中文。一万及以上仍用阿拉伯数字。 */
class ThousandNumberingTest {

    @Test
    void thousandAndThousandTen() throws IOException {
        String canonical = upload(docx(STNumberFormat.CHINESE_COUNTING, 1000, "总则")).canonicalText();
        assertTrue(canonical.contains("一千 总则"));
        assertFalse(canonical.contains("1000 总则"));
        assertTrue(upload(docx(STNumberFormat.CHINESE_COUNTING, 1010, "总则")).canonicalText().contains("一千零一十 总则"));
        assertTrue(upload(docx(STNumberFormat.CHINESE_COUNTING, 1100, "总则")).canonicalText().contains("一千一百 总则"));
    }

    @Test
    void tenThousandStaysArabic() throws IOException {
        String canonical = upload(docx(STNumberFormat.CHINESE_COUNTING, 10000, "总则")).canonicalText();
        assertTrue(canonical.contains("10000 总则"));
        assertFalse(canonical.contains("一万"));
    }

    @Test
    void thousandFormatAndLegalSimplified() throws IOException {
        assertTrue(upload(docx(STNumberFormat.CHINESE_COUNTING_THOUSAND, 2000, "总则")).canonicalText()
                .contains("二千 总则"));
        assertTrue(upload(docx(STNumberFormat.CHINESE_LEGAL_SIMPLIFIED, 1000, "总则")).canonicalText()
                .contains("壹仟 总则"));
    }

    private static byte[] docx(STNumberFormat.Enum format, int start, String text) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
            abstractNum.setAbstractNumId(BigInteger.ZERO);
            CTLvl level = abstractNum.addNewLvl();
            level.setIlvl(BigInteger.ZERO);
            level.addNewStart().setVal(BigInteger.valueOf(start));
            level.addNewNumFmt().setVal(format);
            level.addNewLvlText().setVal("%1");
            XWPFNumbering numbering = document.createNumbering();
            BigInteger numId = numbering.addNum(numbering.addAbstractNum(new XWPFAbstractNum(abstractNum)));
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.setNumID(numId);
            paragraph.setNumILvl(BigInteger.ZERO);
            paragraph.createRun().setText(text);
            document.write(out);
            return out.toByteArray();
        }
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("一千序号");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-thousand");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-thousand", DocumentRole.MAIN,
                new MockMultipartFile("file", "thousand.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
