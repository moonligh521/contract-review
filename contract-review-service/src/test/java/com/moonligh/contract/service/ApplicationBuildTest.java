package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.review.CreateReviewRequest;
import com.moonligh.contract.api.review.ReviewAccepted;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 构建号来自配置。空配置保持空，不写成 phase1。 */
class ApplicationBuildTest {

    private static final String ACCOUNT = "acct-build";
    private static final String TEXT = "甲方：甲公司，乙方：乙公司。价款为人民币一百元，含税，签订后支付。付款期限为三十日。责任上限为已付价款。";

    @Test
    void blankBuildStaysBlank() {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        store.saveMatter(matter(matterId));
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        ReviewService reviews = new ReviewService(store, playbooks, mapper, "");
        var uploaded = new DocumentService(store).upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", "sale.txt", "text/plain", TEXT.getBytes(StandardCharsets.UTF_8)));
        CreateReviewRequest request = new CreateReviewRequest();
        request.setMatterId(matterId);
        request.setDocumentId(uploaded.getDocumentId());
        request.setPlaybookCode("example-sale");
        request.setPlaybookVersion(1);
        ReviewAccepted accepted = reviews.create(request, ACCOUNT);
        assertEquals("", reviews.get(accepted.getReviewId(), ACCOUNT).getExecutionSnapshot().getApplicationBuild());
    }

    @Test
    void configuredBuildIsStored() {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        store.saveMatter(matter(matterId));
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        ReviewService reviews = new ReviewService(store, playbooks, mapper, "20261217");
        var uploaded = new DocumentService(store).upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", "sale.txt", "text/plain", TEXT.getBytes(StandardCharsets.UTF_8)));
        CreateReviewRequest request = new CreateReviewRequest();
        request.setMatterId(matterId);
        request.setDocumentId(uploaded.getDocumentId());
        request.setPlaybookCode("example-sale");
        request.setPlaybookVersion(1);
        ReviewAccepted accepted = reviews.create(request, ACCOUNT);
        assertEquals("20261217", reviews.get(accepted.getReviewId(), ACCOUNT).getExecutionSnapshot().getApplicationBuild());
    }

    private static MatterDetail matter(long matterId) {
        MatterDetail detail = new MatterDetail();
        detail.setMatterId(matterId);
        detail.setTitle("构建号");
        detail.setContractType(ContractType.SALE_OF_GOODS);
        detail.setStance(Stance.PARTY_B);
        detail.setPosture(Posture.STANDARD);
        detail.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        detail.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        detail.setCreatedBy(ACCOUNT);
        return detail;
    }
}
