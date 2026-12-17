package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ExportType;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.SignOffDecision;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.export.CreateExportRequest;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.revision.CreateRevisionsRequest;
import com.moonligh.contract.api.review.CreateReviewRequest;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.FindingLegalBasisItem;
import com.moonligh.contract.api.review.ReviewAccepted;
import com.moonligh.contract.api.signoff.CreateSignOffRequest;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 新快照发布后，已经签核的审查仍引用签核时的那一版。 */
class HistoricalSnapshotTest {

    private static final String ACCOUNT = "acct-history";
    private static final byte[] TEXT = "赔偿不设上限。".getBytes(StandardCharsets.UTF_8);

    @Test
    void signedReviewKeepsTheSnapshotItWasJudgedWith() {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("历史快照");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy(ACCOUNT);
        store.saveMatter(matter);
        store.saveLegalBasis(snapshot(20L, "2020-01-01", "v1", "示例条文", "old"));
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        ReviewService reviews = new ReviewService(store, playbooks, mapper);
        DocumentService documents = new DocumentService(store);
        ReviewAccepted signed = review(store, documents, reviews, matterId, "first.txt");
        reviseAndSign(reviews, signed.getReviewId());
        FindingLegalBasisItem frozen = basis(store, signed.getReviewId());
        assertEquals(20L, frozen.getSnapshotId());
        assertEquals("示例条文", frozen.getOriginalText());

        store.saveLegalBasis(snapshot(21L, "2021-01-01", "v2", "另一版示例", "new"));
        FindingLegalBasisItem after = basis(store, signed.getReviewId());
        assertEquals(20L, after.getSnapshotId());
        assertEquals("示例条文", after.getOriginalText());
        assertEquals("old", after.getContentSha256());
        CreateExportRequest export = new CreateExportRequest();
        export.setReviewId(signed.getReviewId());
        export.setType(ExportType.OPINION_MARKDOWN);
        reviews.createExport(export, ACCOUNT);

        ReviewAccepted later = review(store, documents, reviews, matterId, "second.txt");
        FindingLegalBasisItem fresh = basis(store, later.getReviewId());
        assertEquals(21L, fresh.getSnapshotId());
        assertEquals("另一版示例", fresh.getOriginalText());
    }

    private static ReviewAccepted review(InMemoryContractStore store, DocumentService documents,
                                         ReviewService reviews, long matterId, String name) {
        var uploaded = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", name, "text/plain", TEXT));
        CreateReviewRequest request = new CreateReviewRequest();
        request.setMatterId(matterId);
        request.setDocumentId(uploaded.getDocumentId());
        request.setPlaybookCode("example-sale");
        request.setPlaybookVersion(1);
        return reviews.create(request, ACCOUNT);
    }

    private static void reviseAndSign(ReviewService reviews, long reviewId) {
        CreateRevisionsRequest revisions = new CreateRevisionsRequest();
        revisions.setReviewId(reviewId);
        reviews.createRevisions(revisions, ACCOUNT);
        CreateSignOffRequest sign = new CreateSignOffRequest();
        sign.setReviewId(reviewId);
        sign.setDecision(SignOffDecision.APPROVE);
        sign.setReviewPackageSha256(reviews.get(reviewId, ACCOUNT).getReviewPackageSha256());
        sign.setAcknowledgeRedLines(true);
        sign.setComment("确认当前红线后继续谈");
        reviews.signOff(sign, ACCOUNT);
    }

    private static FindingLegalBasisItem basis(InMemoryContractStore store, long reviewId) {
        FindingItem finding = store.findFindings(reviewId).stream()
                .filter(item -> "wilful-carveout".equals(item.getCheckCode()))
                .findFirst().orElseThrow();
        return finding.getLegalBases().getFirst();
    }

    private static LegalBasisSnapshotDetail snapshot(long id, String effective, String version, String text, String hash) {
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(id);
        detail.setArticleNumber("506");
        detail.setDocumentName("示例法");
        detail.setVersionNo(version);
        detail.setOriginalText(text);
        detail.setEffectiveDate(LocalDate.parse(effective));
        detail.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        detail.setSourceVerification(SourceVerification.VERIFIED);
        detail.setContentSha256(hash);
        detail.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return detail;
    }
}
