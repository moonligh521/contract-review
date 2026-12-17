package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.review.CreateReviewRequest;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 示例启动写入的第五百零六条能挂到故意免责风险上。 */
class CivilCode506SeedTest {

    @Test
    void seededArticleAttachesToWilfulRisk() {
        InMemoryContractStore store = new InMemoryContractStore();
        String account = "acct-506";
        long matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("免责示例");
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
        playbooks.seedCivilCode506();
        playbooks.seedCivilCode506();
        assertEquals(1, store.findLegalBases().size());
        DocumentService documents = new DocumentService(store);
        var uploaded = documents.upload(matterId, account, DocumentRole.MAIN,
                new MockMultipartFile("file", "wilful.txt", "text/plain",
                        "任何损失均不赔偿。".getBytes(StandardCharsets.UTF_8)));
        ReviewService reviews = new ReviewService(store, playbooks, mapper);
        CreateReviewRequest request = new CreateReviewRequest();
        request.setMatterId(matterId);
        request.setDocumentId(uploaded.getDocumentId());
        request.setPlaybookCode("example-sale");
        request.setPlaybookVersion(1);
        long reviewId = reviews.create(request, account).getReviewId();
        FindingItem wilful = store.findFindings(reviewId).stream()
                .filter(item -> "wilful-carveout".equals(item.getCheckCode()))
                .findFirst().orElseThrow();
        assertEquals(CheckStatus.RISK, wilful.getStatus());
        assertEquals(PlaybookService.CIVIL_CODE_506_TEXT, wilful.getLegalBases().getFirst().getOriginalText());
        assertTrue(wilful.getLegalBases().getFirst().getOriginalText().contains("故意或者重大过失"));
        int findings = store.findFindings(reviewId).size();
        String hash = store.findDocument(uploaded.getDocumentId()).detail().getContentSha256();
        reviews.applyStage(new ReviewStageMessage(reviewId, 4, hash, reviewId + ":4:" + hash));
        assertEquals(findings, store.findFindings(reviewId).size());
    }
}
