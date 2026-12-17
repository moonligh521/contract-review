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
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 规范文本偏移能回到正文 run 和表格单元格，排除项写下原因。 */
class SourceAnchorLookupTest {

    @Test
    void canonicalOffsetMapsBackToRunTableAndExclusionReason() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var paragraph = document.createParagraph();
            paragraph.createRun().setText("甲");
            paragraph.createRun().setText("公司");
            document.createTable(1, 1).getRow(0).getCell(0).setText("单价一百。");
            document.createHeader(HeaderFooterType.DEFAULT).createParagraph().createRun().setText("页眉不进正文");
            document.write(out);
            raw = out.toByteArray();
        }
        ContractRepository.StoredDocument stored = upload(raw);
        String canonical = stored.canonicalText();
        assertTrue(canonical.contains("甲公司"));
        assertTrue(canonical.contains("单价一百。"));
        assertFalse(canonical.contains("页眉不进正文"));
        List<SourceAnchorDto> anchors = stored.detail().getSourceAnchors();
        SourceAnchorDto company = covering(anchors, canonical.indexOf("公司"));
        assertEquals(DocumentPart.BODY, company.getDocumentPart());
        assertEquals("公司", company.getSourceText());
        assertEquals(1, company.getRunStart());
        assertEquals(2, company.getRunEnd());
        assertEquals("公司", canonical.substring(company.getCanonicalStart(), company.getCanonicalEnd()));
        SourceAnchorDto price = covering(anchors, canonical.indexOf("单价一百。"));
        assertEquals(DocumentPart.TABLE, price.getDocumentPart());
        assertEquals("单价一百。", price.getSourceText());
        assertEquals("单价一百。", canonical.substring(price.getCanonicalStart(), price.getCanonicalEnd()));
        SourceAnchorDto header = anchors.stream()
                .filter(anchor -> anchor.getDocumentPart() == DocumentPart.HEADER)
                .findFirst().orElseThrow();
        assertFalse(header.isIncludedInReview());
        assertEquals(ExclusionReason.FIRST_PHASE_EXCLUDED, header.getExclusionReason());
        assertEquals("页眉不进正文", header.getSourceText());
    }

    private static SourceAnchorDto covering(List<SourceAnchorDto> anchors, int offset) {
        for (SourceAnchorDto anchor : anchors) {
            if (!anchor.isIncludedInReview() || anchor.getCanonicalStart() == null || anchor.getCanonicalEnd() == null) {
                continue;
            }
            if (offset >= anchor.getCanonicalStart() && offset < anchor.getCanonicalEnd()) {
                return anchor;
            }
        }
        throw new AssertionError("偏移 " + offset + " 没有来源锚点");
    }

    private static ContractRepository.StoredDocument upload(byte[] raw) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("锚点");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-anchor");
        store.saveMatter(matter);
        DocumentService documents = new DocumentService(store);
        var uploaded = documents.upload(matterId, "acct-anchor", DocumentRole.MAIN,
                new MockMultipartFile("file", "anchor.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        return store.findDocument(uploaded.getDocumentId());
    }
}
