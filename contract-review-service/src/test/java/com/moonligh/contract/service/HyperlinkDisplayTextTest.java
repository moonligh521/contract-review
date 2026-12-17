package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.review.CreateReviewRequest;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFHyperlinkRun;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 超链接的显示文字进入规范文本，并能从来源锚点复原。 */
class HyperlinkDisplayTextTest {

    private static final String DISPLAY = "付款期限为九十日。";

    @Test
    void hyperlinkDisplayTextIsReviewedAndRestored() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFHyperlinkRun link = document.createParagraph().createHyperlinkRun("https://example.com/terms");
            link.setText(DISPLAY);
            document.write(out);
            raw = out.toByteArray();
        }
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("超链接");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-link");
        store.saveMatter(matter);
        DocumentService documents = new DocumentService(store);
        var uploaded = documents.upload(matterId, "acct-link", DocumentRole.MAIN,
                new MockMultipartFile("file", "link.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        ContractRepository.StoredDocument stored = store.findDocument(uploaded.getDocumentId());
        assertTrue(stored.canonicalText().contains(DISPLAY));
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        CreateReviewRequest request = new CreateReviewRequest();
        request.setMatterId(matterId);
        request.setDocumentId(uploaded.getDocumentId());
        request.setPlaybookCode("example-sale");
        request.setPlaybookVersion(1);
        var accepted = new ReviewService(store, playbooks, mapper).create(request, "acct-link");
        FindingItem risk = store.findFindings(accepted.getReviewId()).stream()
                .filter(item -> "payment-days".equals(item.getCheckCode()))
                .filter(item -> item.getStatus() == CheckStatus.RISK)
                .findFirst().orElseThrow();
        String restored = DocumentService.sourceText(stored.detail().getSourceAnchors(),
                risk.getEvidence().getCharStart(), risk.getEvidence().getCharEnd());
        assertEquals(risk.getEvidence().getQuote(), restored);
        assertEquals("九十日", restored);
        SourceAnchorDto anchor = stored.detail().getSourceAnchors().stream()
                .filter(item -> item.isIncludedInReview() && item.getSourceText() != null
                        && item.getSourceText().contains(DISPLAY))
                .findFirst().orElseThrow();
        assertTrue(anchor.getSourceText().contains(DISPLAY));
    }
}
