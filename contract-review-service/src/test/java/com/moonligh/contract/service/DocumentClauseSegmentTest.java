package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.SegmentMode;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentClauseSegmentTest {

    private static final String ACCOUNT = "acct-segment";

    private InMemoryContractStore store;
    private DocumentService documents;
    private long matterId;

    @BeforeEach
    void setUp() {
        store = new InMemoryContractStore();
        matterId = store.nextId();
        MatterDetail matter = new MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("切分验收");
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
    void uploadTxtSplitsOnArticleTitles() {
        byte[] raw = """
                第一条 付款\r\n\r\n三十日内支付货款。\r\n\r\n第二条 交付\r\n\r\n交付地点为仓库。
                """.stripIndent().getBytes(StandardCharsets.UTF_8);
        ContractRepository.StoredDocument stored = upload(raw, "sale.txt", "text/plain");
        List<ContractRepository.Clause> clauses = clausesOf(stored);

        assertEquals(SegmentMode.HEADING, stored.detail().getSegmentMode());
        assertEquals(2, clauses.size());
        assertEquals("c0001", clauses.get(0).code());
        assertEquals("c0002", clauses.get(1).code());
        assertEquals("第一条 付款\n\n三十日内支付货款。", clauses.get(0).text());
        assertEquals("第二条 交付\n\n交付地点为仓库。", clauses.get(1).text());
        assertSpans(stored.canonicalText(), clauses);
    }

    @Test
    void uploadDocxSplitsOnHeadingStyle() throws IOException {
        byte[] raw = docx("Heading1", "付款安排", null, "三十日内支付货款。");
        ContractRepository.StoredDocument stored = upload(raw, "sale.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        List<ContractRepository.Clause> clauses = clausesOf(stored);

        assertEquals("付款安排\n三十日内支付货款。", stored.canonicalText());
        assertEquals(SegmentMode.HEADING, stored.detail().getSegmentMode());
        assertEquals(1, clauses.size());
        assertEquals("c0001", clauses.getFirst().code());
        assertEquals(stored.canonicalText(), clauses.getFirst().text());
        assertSpans(stored.canonicalText(), clauses);
    }

    @Test
    void paragraphsFallbackWhenNoTitle() {
        byte[] raw = "甲方供货。\n\n乙方付款。".getBytes(StandardCharsets.UTF_8);
        ContractRepository.StoredDocument stored = upload(raw, "sale.txt", "text/plain");
        List<ContractRepository.Clause> clauses = clausesOf(stored);

        assertEquals(SegmentMode.PARAGRAPH_FALLBACK, stored.detail().getSegmentMode());
        assertEquals(List.of("c0001", "c0002"), clauses.stream().map(ContractRepository.Clause::code).toList());
        assertEquals("甲方供货。", clauses.get(0).text());
        assertEquals("乙方付款。", clauses.get(1).text());
        assertSpans(stored.canonicalText(), clauses);
    }

    @Test
    void canonicalKeepsBodyAndDropsOnlyTrailingSpace() {
        byte[] raw = "  甲方供货。\n\n\n乙方付款。 \n".getBytes(StandardCharsets.UTF_8);
        ContractRepository.StoredDocument stored = upload(raw, "sale.txt", "text/plain");

        assertEquals("  甲方供货。\n\n\n乙方付款。", stored.canonicalText());
    }

    @Test
    void whitespaceOnlyTxtIsRejected() {
        byte[] raw = " \r\n".getBytes(StandardCharsets.UTF_8);
        BusinessException error = assertThrows(BusinessException.class,
                () -> documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                        new MockMultipartFile("file", "blank.txt", "text/plain", raw)));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_PARSE_FAILED.getCode(), error.getCode());
    }

    private ContractRepository.StoredDocument upload(byte[] raw, String name, String mediaType) {
        var upload = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", name, mediaType, raw));
        ContractRepository.StoredDocument stored = store.findDocument(upload.getDocumentId());
        DocumentDetail detail = documents.get(upload.getDocumentId(), ACCOUNT);
        assertEquals(stored.detail().getSegmentMode(), detail.getSegmentMode());
        return stored;
    }

    private List<ContractRepository.Clause> clausesOf(ContractRepository.StoredDocument stored) {
        List<ContractRepository.Clause> clauses = new ArrayList<>();
        for (long clauseId : stored.clauseIds()) {
            clauses.add(store.findClause(clauseId));
        }
        return clauses;
    }

    private static void assertSpans(String canonical, List<ContractRepository.Clause> clauses) {
        for (ContractRepository.Clause clause : clauses) {
            assertTrue(clause.start() >= 0 && clause.end() <= canonical.length());
            assertEquals(clause.text(), canonical.substring(clause.start(), clause.end()));
        }
    }

    private static byte[] docx(String firstStyle, String firstText, String secondStyle, String secondText)
            throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph first = document.createParagraph();
            first.setStyle(firstStyle);
            first.createRun().setText(firstText);
            XWPFParagraph second = document.createParagraph();
            if (secondStyle != null) {
                second.setStyle(secondStyle);
            }
            second.createRun().setText(secondText);
            document.write(out);
            return out.toByteArray();
        }
    }

}
