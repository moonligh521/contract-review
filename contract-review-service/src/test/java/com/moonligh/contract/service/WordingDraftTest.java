package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Drafter;
import com.moonligh.contract.api.enums.ExportType;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.RevisionFlag;
import com.moonligh.contract.api.enums.SignOffDecision;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.export.CreateExportRequest;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.matter.MatterDetail;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 措辞改写不能丢掉模板里的数字，也不能在指标变差时替换模板。 */
class WordingDraftTest {

    @Test
    void droppedFloorStaysOutOfExport() throws Exception {
        WordingDrafter.Draft kept = WordingDrafter.draft("付款期限调整为三十日。", "付款期限调整为三十日。");
        assertEquals(Drafter.MODEL, kept.drafter());
        assertFalse(kept.flags().contains(RevisionFlag.FLOOR_DROPPED));
        WordingDrafter.Draft dropped = WordingDrafter.draft("付款期限调整为三十日。", "付款期限调整为日。");
        assertTrue(dropped.flags().contains(RevisionFlag.FLOOR_DROPPED));
        assertFalse(WordingDrafter.eligible(SignOffDecision.RETURN, List.of()));
        assertFalse(WordingDrafter.eligible(SignOffDecision.APPROVE, List.of(RevisionFlag.FLOOR_DROPPED)));
        assertTrue(WordingDrafter.eligible(SignOffDecision.APPROVE, List.of()));

        String keptXml = exportDocx(template -> template.replace("。", "，并写明币种。"));
        assertTrue(keptXml.contains("并写明币种"));
        String xml = exportDocx(template -> template.replace("三十", ""));
        assertFalse(xml.contains("付款期限调整为三十日。"));
        assertFalse(xml.contains("付款期限调整为日。"));
    }

    @Test
    void worseMetricsKeepTemplate() throws Exception {
        assertTrue(WordingDrafter.keepTemplate(
                new WordingDrafter.Metrics(0, 0, 0),
                new WordingDrafter.Metrics(0, 1, 0)));
        String xml = exportDocx(template -> template + "已核验");
        assertTrue(xml.contains("付款期限调整为三十日。"));
        assertFalse(xml.contains("已核验"));
    }

    private static String exportDocx(WordingSource source) throws Exception {
        InMemoryContractStore store = new InMemoryContractStore();
        String account = "acct-word";
        long matterId = store.nextId();
        MatterDetail matter = new MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("措辞");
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
        DocumentService documents = new DocumentService(store);
        var uploaded = documents.upload(matterId, account, DocumentRole.MAIN,
                new MockMultipartFile("file", "pay.docx",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        docx("付款期限为九十日。")));
        ReviewService reviews = new ReviewService(store, playbooks, mapper, source);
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
            return document.getDocument().xmlText();
        }
    }

    private static byte[] docx(String text) throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText(text);
            document.write(out);
            return out.toByteArray();
        }
    }
}
