package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityValueType;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.playbook.CreatePlaybookRequest;
import com.moonligh.contract.api.playbook.PublishPlaybookRequest;
import com.moonligh.contract.api.playbook.ValidatePlaybookRequest;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegalBasisResolveTest {

    @Test
    void dateSelectsTheLaterApplicableSnapshot() {
        LegalBasisSnapshotDetail older = snapshot("506", LocalDate.parse("2020-01-01"), null);
        LegalBasisSnapshotDetail later = snapshot("506", LocalDate.parse("2021-01-01"), null);
        LegalBasisSnapshotDetail chosen = LegalBasisResolver.applicable(
                List.of(older, later), "506", LocalDate.parse("2026-01-01"));
        assertEquals(later.getSnapshotId(), chosen.getSnapshotId());
        assertTrue(LegalBasisResolver.applicable(List.of(later), "506", null) == null);
        assertTrue(LegalBasisResolver.applicable(List.of(later), "506", LocalDate.parse("2019-01-01")) == null);
    }

    @Test
    void applicableSnapshotStaysOnTheFindingAndReplayDoesNotDuplicate() {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        MatterDetail matter = new MatterDetail();
        matter.setMatterId(matterId);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedBy("acct");
        store.saveMatter(matter);
        LegalBasisSnapshotDetail basis = snapshot("506", LocalDate.parse("2021-01-01"), null);
        basis.setOriginalText("示例条文");
        store.saveLegalBasis(basis);

        long documentId = store.nextId();
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", "赔偿不设上限。", 0, "赔偿不设上限。".length());
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, clause.text(), List.of(clause.id())));
        store.saveClause(clause);

        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        review.setMatterId(matterId);
        store.saveReview(review);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("wilful-carveout"))
                .findFirst().orElseThrow();
        CheckJudge judge = new CheckJudge(store);
        judge.run(review, store.findDocument(documentId), List.of(check));
        judge.run(review, store.findDocument(documentId), List.of(check));

        List<FindingItem> findings = store.findFindings(review.getReviewId());
        assertEquals(1, findings.size());
        assertEquals(CheckStatus.RISK, findings.getFirst().getStatus());
        assertEquals(basis.getSnapshotId(), findings.getFirst().getLegalBases().getFirst().getSnapshotId());
        assertEquals("示例条文", findings.getFirst().getLegalBases().getFirst().getOriginalText());
    }

    @Test
    void twoPaymentDeviationsBothStay() {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        ContractRepository.Clause first = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", "付款期限为九十日。", 0, 9);
        ContractRepository.Clause second = new ContractRepository.Clause(
                store.nextId(), documentId, "c0002", "另付九十日。", 10, 16);
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, "付款期限为九十日。\n另付九十日。",
                List.of(first.id(), second.id())));
        store.saveClause(first);
        store.saveClause(second);
        store.saveCell(new ContractRepository.Cell(store.nextId(), documentId, first.id(),
                EntityType.PAYMENT_PERIOD_DAYS, EntitySource.PARSER, EntityCellStatus.SINGLE_SOURCE,
                EntityValueType.NUMBER, null, new BigDecimal("90"), null, null, "九十日", 0, 9));
        store.saveCell(new ContractRepository.Cell(store.nextId(), documentId, second.id(),
                EntityType.PAYMENT_PERIOD_DAYS, EntitySource.PARSER, EntityCellStatus.SINGLE_SOURCE,
                EntityValueType.NUMBER, null, new BigDecimal("90"), null, null, "九十日", 10, 16));
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        store.saveReview(review);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("payment-days"))
                .findFirst().orElseThrow();
        new CheckJudge(store).run(review, store.findDocument(documentId), List.of(check));
        long risks = store.findFindings(review.getReviewId()).stream()
                .filter(item -> item.getStatus() == CheckStatus.RISK)
                .count();
        assertEquals(2, risks);
    }

    @Test
    void playbookPublishNeedsAPublishedSnapshot() {
        InMemoryContractStore store = new InMemoryContractStore();
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        CreatePlaybookRequest create = new CreatePlaybookRequest();
        create.setPlaybookCode("sale-legal");
        create.setVersion(1);
        create.setContractType(ContractType.SALE_OF_GOODS);
        create.setStance(Stance.PARTY_B);
        create.setPosture(Posture.STANDARD);
        create.setDisclaimer("示例口径。");
        create.setRules(SalePlaybook.rules());
        create.setChecks(SalePlaybook.checks());
        playbooks.create(create, "acct");
        ValidatePlaybookRequest validate = new ValidatePlaybookRequest();
        validate.setPlaybookCode("sale-legal");
        validate.setVersion(1);
        var validated = playbooks.validate(validate);
        PublishPlaybookRequest publish = new PublishPlaybookRequest();
        publish.setPlaybookCode("sale-legal");
        publish.setVersion(1);
        publish.setExpectedContentSha256(validated.getContentSha256());
        BusinessException blocked = assertThrows(BusinessException.class, () -> playbooks.publish(publish));
        assertEquals(ErrorCode.CONTRACT_PLAYBOOK_PUBLISH_CONFLICT.getCode(), blocked.getCode());

        store.saveLegalBasis(snapshot("506", LocalDate.parse("2021-01-01"), null));
        assertEquals(com.moonligh.contract.api.enums.PlaybookStatus.PUBLISHED,
                playbooks.publish(publish).getStatus());
    }

    private static LegalBasisSnapshotDetail snapshot(String article, LocalDate effective, LocalDate expiry) {
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(article.equals("506") && effective.equals(LocalDate.parse("2021-01-01")) ? 21L : 20L);
        detail.setArticleNumber(article);
        detail.setDocumentName("示例法");
        detail.setOriginalText("示例条文");
        detail.setEffectiveDate(effective);
        detail.setExpiryDate(expiry);
        detail.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        detail.setSourceVerification(SourceVerification.VERIFIED);
        detail.setContentSha256("abc");
        detail.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return detail;
    }
}
