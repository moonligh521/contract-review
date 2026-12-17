package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 正文段落里的制表符和软换行留在规范文本里，并能复原。 */
class ParagraphWhitespaceTest {

    @Test
    void tabStaysInCanonicalAndRestores() throws IOException {
        ContractRepository.StoredDocument stored = upload(tabDocx());
        String canonical = stored.canonicalText();
        String phrase = "付款\t期限为九十日。";
        assertTrue(canonical.contains(phrase));
        assertFalse(canonical.contains("正文无制表。\t") || canonical.startsWith("\t正文无制表。"));
        int at = canonical.indexOf(phrase);
        assertEquals(phrase, DocumentService.sourceText(stored.detail().getSourceAnchors(), at, at + phrase.length()));
        SourceAnchorDto tab = stored.detail().getSourceAnchors().stream()
                .filter(item -> item.getSourceText() != null && item.getSourceText().contains("\t"))
                .findFirst().orElseThrow();
        assertEquals(0, tab.getRunStart());
        assertEquals(1, tab.getRunEnd());
        assertEquals("付款\t", tab.getSourceText());
    }

    @Test
    void softBreakStaysInCanonicalAndRestores() throws IOException {
        ContractRepository.StoredDocument stored = upload(breakDocx());
        String canonical = stored.canonicalText();
        String phrase = "付款期限为\n九十日。";
        assertTrue(canonical.contains(phrase));
        int at = canonical.indexOf(phrase);
        assertEquals(phrase, DocumentService.sourceText(stored.detail().getSourceAnchors(), at, at + phrase.length()));
        SourceAnchorDto line = stored.detail().getSourceAnchors().stream()
                .filter(item -> item.getSourceText() != null && item.getSourceText().contains("\n"))
                .findFirst().orElseThrow();
        assertEquals(0, line.getRunStart());
        assertEquals(1, line.getRunEnd());
        assertEquals("付款期限为\n", line.getSourceText());
    }

    @Test
    void tabOnlyDocumentIsRejected() throws IOException {
        BusinessException error = assertThrows(BusinessException.class, () -> upload(tabOnlyDocx()));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED.getCode(), error.getCode());
    }

    private static byte[] tabDocx() throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFRun first = document.createParagraph().createRun();
            first.setText("付款");
            first.addTab();
            document.getParagraphs().getFirst().createRun().setText("期限为九十日。");
            document.createParagraph().createRun().setText("正文无制表。");
            document.write(out);
            return out.toByteArray();
        }
    }

    private static byte[] breakDocx() throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFRun first = document.createParagraph().createRun();
            first.setText("付款期限为");
            first.addBreak();
            document.getParagraphs().getFirst().createRun().setText("九十日。");
            document.write(out);
            return out.toByteArray();
        }
    }

    private static byte[] tabOnlyDocx() throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().addTab();
            document.write(out);
            return out.toByteArray();
        }
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("段落空白");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-space");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-space", DocumentRole.MAIN,
                new MockMultipartFile("file", "space.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
