package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ExportType;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.SignOffDecision;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.export.CreateExportRequest;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.review.CreateReviewRequest;
import com.moonligh.contract.api.revision.CreateRevisionsRequest;
import com.moonligh.contract.api.signoff.CreateSignOffRequest;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 签核后的修订清单能写成带批注和修订的 docx。 */
class DocxExportTest {

    @Test
    void signedRevisionBecomesDocxCommentAndTrackChange() throws Exception {
        InMemoryContractStore store = new InMemoryContractStore();
        String account = "acct-docx";
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("修订稿");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy(account);
        store.saveMatter(matter);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        byte[] source = docx("付款期限为九十日。");
        DocumentService documents = new DocumentService(store);
        var uploaded = documents.upload(matterId, account, DocumentRole.MAIN,
                new MockMultipartFile("file", "pay.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document", source));
        ReviewService reviews = new ReviewService(store, playbooks, mapper);
        CreateReviewRequest review = new CreateReviewRequest();
        review.setMatterId(matterId);
        review.setDocumentId(uploaded.getDocumentId());
        review.setPlaybookCode("example-sale");
        review.setPlaybookVersion(1);
        long reviewId = reviews.create(review, account).getReviewId();
        CreateRevisionsRequest revisions = new CreateRevisionsRequest();
        revisions.setReviewId(reviewId);
        reviews.createRevisions(revisions, account);
        CreateSignOffRequest sign = new CreateSignOffRequest();
        sign.setReviewId(reviewId);
        sign.setDecision(SignOffDecision.APPROVE);
        sign.setReviewPackageSha256(reviews.get(reviewId, account).getReviewPackageSha256());
        sign.setAcknowledgeRedLines(true);
        sign.setComment("确认当前红线后继续谈");
        reviews.signOff(sign, account);
        CreateExportRequest export = new CreateExportRequest();
        export.setReviewId(reviewId);
        export.setType(ExportType.DOCX_REVISION);
        var created = reviews.createExport(export, account);
        String encoded = String.valueOf(reviews.export(created.getExportId(), account).getContent());
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(Base64.getDecoder().decode(encoded)))) {
            assertFalse(document.getComments() == null || document.getComments().length == 0);
            String xml = document.getDocument().xmlText();
            assertTrue(xml.contains("付款期限调整为三十日。"));
            assertTrue(xml.contains("w:ins") || xml.contains("w:del"));
        }
        assertEquals(ExportType.DOCX_REVISION, created.getType());
    }

    /** 一段文字的 docx。 */
    private static byte[] docx(String text) throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText(text);
            document.write(out);
            return out.toByteArray();
        }
    }
}
