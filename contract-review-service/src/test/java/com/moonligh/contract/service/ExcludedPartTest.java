package com.moonligh.contract.service;

import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ExclusionReason;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.usermodel.XWPFComment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 页脚、批注和尾注有文字时记为排除，不进入规范文本。 */
class ExcludedPartTest {

    @Test
    void footerCommentAndEndnoteStayOutOfCanonical() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("正文条款。");
            document.createFooter(HeaderFooterType.DEFAULT).createParagraph().createRun().setText("页脚不进正文");
            XWPFComment comment = document.createComments().createComment(BigInteger.ONE);
            comment.createParagraph().createRun().setText("批注不进正文");
            document.createEndnote().createParagraph().createRun().setText("尾注不进正文");
            document.write(out);
            raw = out.toByteArray();
        }
        ContractRepository.StoredDocument stored = upload(raw);
        String canonical = stored.canonicalText();
        assertTrue(canonical.contains("正文条款。"));
        assertFalse(canonical.contains("页脚不进正文"));
        assertFalse(canonical.contains("批注不进正文"));
        assertFalse(canonical.contains("尾注不进正文"));
        List<SourceAnchorDto> anchors = stored.detail().getSourceAnchors();
        assertExcluded(anchors, DocumentPart.FOOTER, "页脚不进正文");
        assertExcluded(anchors, DocumentPart.COMMENT, "批注不进正文");
        assertExcluded(anchors, DocumentPart.ENDNOTE, "尾注不进正文");
    }

    @Test
    void blankFooterIsNotRecorded() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("正文条款。");
            document.createFooter(HeaderFooterType.DEFAULT).createParagraph();
            document.write(out);
            raw = out.toByteArray();
        }
        ContractRepository.StoredDocument stored = upload(raw);
        assertTrue(stored.canonicalText().contains("正文条款。"));
        boolean footer = stored.detail().getSourceAnchors().stream()
                .anyMatch(anchor -> anchor.getDocumentPart() == DocumentPart.FOOTER);
        assertFalse(footer);
    }

    private static void assertExcluded(List<SourceAnchorDto> anchors, DocumentPart part, String text) {
        SourceAnchorDto anchor = anchors.stream()
                .filter(item -> item.getDocumentPart() == part)
                .findFirst().orElseThrow();
        assertEquals(text, anchor.getSourceText());
        assertFalse(anchor.isIncludedInReview());
        assertEquals(ExclusionReason.FIRST_PHASE_EXCLUDED, anchor.getExclusionReason());
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("排除部件");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-excluded");
        store.saveMatter(matter);
        var uploaded = new DocumentService(store).upload(matterId, "acct-excluded", DocumentRole.MAIN,
                new MockMultipartFile("file", "excluded.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
