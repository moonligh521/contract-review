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

/** 十进制多级编号进入规范文本，并能从来源锚点复原。 */
class NumberingLabelTest {

    @Test
    void decimalNumberingIsInCanonicalAndRestores() throws IOException {
        ContractRepository.StoredDocument stored = upload(docx());
        String canonical = stored.canonicalText();
        assertTrue(canonical.contains("1 总则"));
        assertTrue(canonical.contains("1.1 付款期限为九十日。"));
        assertTrue(canonical.contains("1.2 责任上限为已付价款。"));
        assertTrue(canonical.contains("正文无编号。"));
        assertFalse(canonical.contains("1.3 正文无编号。"));
        int at = canonical.indexOf("1.1");
        assertEquals("1.1", DocumentService.sourceText(stored.detail().getSourceAnchors(), at, at + 3));
    }

    private static byte[] docx() throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
            abstractNum.setAbstractNumId(BigInteger.ZERO);
            level(abstractNum, 0, "%1");
            level(abstractNum, 1, "%1.%2");
            XWPFNumbering numbering = document.createNumbering();
            BigInteger abstractId = numbering.addAbstractNum(new XWPFAbstractNum(abstractNum));
            BigInteger numId = numbering.addNum(abstractId);
            numbered(document, numId, 0, "总则");
            numbered(document, numId, 1, "付款期限为九十日。");
            numbered(document, numId, 1, "责任上限为已付价款。");
            document.createParagraph().createRun().setText("正文无编号。");
            document.write(out);
            return out.toByteArray();
        }
    }

    private static void level(CTAbstractNum abstractNum, int ilvl, String text) {
        CTLvl level = abstractNum.addNewLvl();
        level.setIlvl(BigInteger.valueOf(ilvl));
        level.addNewStart().setVal(BigInteger.ONE);
        level.addNewNumFmt().setVal(STNumberFormat.DECIMAL);
        level.addNewLvlText().setVal(text);
    }

    private static void numbered(XWPFDocument document, BigInteger numId, int ilvl, String text) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setNumID(numId);
        paragraph.setNumILvl(BigInteger.valueOf(ilvl));
        paragraph.createRun().setText(text);
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("多级编号");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-number");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-number", DocumentRole.MAIN,
                new MockMultipartFile("file", "number.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
