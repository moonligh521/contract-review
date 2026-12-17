package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.review.CreateReviewRequest;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** 对外引用的规范区间能用来源锚点复原相同文本。 */
class SourceTextRestoreTest {

    @Test
    void findingQuoteRestoresFromTheRunAnchor() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var paragraph = document.createParagraph();
            paragraph.createRun().setText("付款期限为");
            paragraph.createRun().setText("九十日。");
            document.write(out);
            raw = out.toByteArray();
        }
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("复原");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy("acct-restore");
        store.saveMatter(matter);
        DocumentService documents = new DocumentService(store);
        var uploaded = documents.upload(matterId, "acct-restore", DocumentRole.MAIN,
                new MockMultipartFile("file", "pay.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", raw));
        ContractRepository.StoredDocument stored = store.findDocument(uploaded.getDocumentId());
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        ReviewService reviews = new ReviewService(store, playbooks, mapper);
        CreateReviewRequest request = new CreateReviewRequest();
        request.setMatterId(matterId);
        request.setDocumentId(uploaded.getDocumentId());
        request.setPlaybookCode("example-sale");
        request.setPlaybookVersion(1);
        var accepted = reviews.create(request, "acct-restore");
        FindingItem risk = store.findFindings(accepted.getReviewId()).stream()
                .filter(item -> "payment-days".equals(item.getCheckCode()))
                .filter(item -> item.getStatus() == CheckStatus.RISK)
                .findFirst().orElseThrow();
        int start = risk.getEvidence().getCharStart();
        int end = risk.getEvidence().getCharEnd();
        List<SourceAnchorDto> anchors = stored.detail().getSourceAnchors();
        String restored = DocumentService.sourceText(anchors, start, end);
        assertEquals(risk.getEvidence().getQuote(), restored);
        assertEquals("九十日", restored);
        SourceAnchorDto run = anchors.stream()
                .filter(anchor -> anchor.isIncludedInReview()
                        && anchor.getCanonicalStart() <= start && start < anchor.getCanonicalEnd())
                .findFirst().orElseThrow();
        assertEquals(DocumentPart.BODY, run.getDocumentPart());
        assertEquals(1, run.getRunStart());
        assertEquals("九十日。", run.getSourceText());
        assertNotNull(restored);
    }
}
