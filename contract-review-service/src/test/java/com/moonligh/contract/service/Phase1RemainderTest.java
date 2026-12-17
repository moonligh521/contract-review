package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ExportType;
import com.moonligh.contract.api.enums.InsertionAnchorType;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.ModelRelation;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.ReviewJobStatus;
import com.moonligh.contract.api.enums.ReviewStage;
import com.moonligh.contract.api.enums.RevisionFlag;
import com.moonligh.contract.api.enums.SignOffDecision;
import com.moonligh.contract.api.enums.SignOffOutcome;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.export.CreateExportRequest;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.playbook.CheckReferenceDto;
import com.moonligh.contract.api.playbook.CreatePlaybookRequest;
import com.moonligh.contract.api.playbook.ValidatePlaybookRequest;
import com.moonligh.contract.api.revision.CreateRevisionsRequest;
import com.moonligh.contract.api.revision.RevisionItem;
import com.moonligh.contract.api.review.CreateReviewRequest;
import com.moonligh.contract.api.review.ExecutionSnapshotDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewAccepted;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.api.signoff.CreateSignOffRequest;
import com.moonligh.contract.api.signoff.SignOffResult;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 第一期尚未单独验收的行为：快照、含糊规则、签核、文末插入、消息重放、模型条号和超时。 */
class Phase1RemainderTest {

    private static final String ACCOUNT = "acct-rest";
    private static final String CLEAN = "甲方：甲公司，乙方：乙公司。价款为人民币一百元，含税，签订后支付。付款期限为三十日。责任上限为已付价款。";

    @Test
    void judgedReviewKeepsExecutionSnapshot() {
        Harness harness = harness(false);
        ReviewAccepted accepted = harness.review(CLEAN.getBytes(StandardCharsets.UTF_8), "clean.txt");
        ExecutionSnapshotDto snapshot = harness.reviews.get(accepted.getReviewId(), ACCOUNT).getExecutionSnapshot();
        assertEquals("phase1", snapshot.getApplicationBuild());
        assertEquals("deterministic-1", snapshot.getRuleExecutorVersion());
        assertEquals("poi-5.4.1", snapshot.getDocxParserVersion());
        assertEquals("heading-1", snapshot.getSegmenterVersion());
        assertEquals("1", snapshot.getOutputSchemaVersion());
        assertEquals(ReviewService.checkDefinitionHash(SalePlaybook.rules()), snapshot.getCheckDefinitionSha256());
    }

    @Test
    void vagueWordingCannotBeValidated() {
        Harness harness = harness(false);
        CheckDefinitionDto rule = SalePlaybook.rules().stream()
                .filter(item -> item.getCheckCode().equals("payment-days"))
                .findFirst().orElseThrow();
        rule.setPreferredText("视情况调整付款期限。");
        CreatePlaybookRequest create = new CreatePlaybookRequest();
        create.setPlaybookCode("vague-sale");
        create.setVersion(1);
        create.setContractType(ContractType.SALE_OF_GOODS);
        create.setStance(Stance.PARTY_B);
        create.setPosture(Posture.STANDARD);
        create.setDisclaimer("示例口径。");
        create.setRules(List.of(rule));
        CheckReferenceDto reference = new CheckReferenceDto();
        reference.setCheckCode("payment-days");
        create.setChecks(List.of(reference));
        harness.playbooks.create(create, ACCOUNT);
        ValidatePlaybookRequest validate = new ValidatePlaybookRequest();
        validate.setPlaybookCode("vague-sale");
        validate.setVersion(1);
        BusinessException error = assertThrows(BusinessException.class, () -> harness.playbooks.validate(validate));
        assertEquals(ErrorCode.CONTRACT_PLAYBOOK_VALIDATION_FAILED.getCode(), error.getCode());
    }

    @Test
    void signOffWithoutRedLinesIsApprovedAndAcknowledgedRedLinesStayVisible() {
        Harness harness = harness(false);
        ReviewAccepted clean = harness.review(CLEAN.getBytes(StandardCharsets.UTF_8), "clean.txt");
        harness.revise(clean.getReviewId());
        SignOffResult approved = harness.reviews.signOff(sign(harness, clean.getReviewId(), false), ACCOUNT);
        assertEquals(SignOffOutcome.APPROVED, approved.getOutcome());

        ReviewAccepted red = harness.review("付款期限为九十日。".getBytes(StandardCharsets.UTF_8), "red.txt");
        harness.revise(red.getReviewId());
        SignOffResult acknowledged = harness.reviews.signOff(sign(harness, red.getReviewId(), true), ACCOUNT);
        assertEquals(SignOffOutcome.APPROVED_WITH_ACKNOWLEDGED_RED_LINES, acknowledged.getOutcome());
        CreateExportRequest export = new CreateExportRequest();
        export.setReviewId(red.getReviewId());
        export.setType(ExportType.OPINION_MARKDOWN);
        var created = harness.reviews.createExport(export, ACCOUNT);
        String opinion = String.valueOf(harness.reviews.export(created.getExportId(), ACCOUNT).getContent());
        assertTrue(opinion.contains("红线"));
    }

    @Test
    void missingClauseInsertsAtDocumentEnd() {
        Harness harness = harness(false);
        ReviewAccepted accepted = harness.review("见附件。".getBytes(StandardCharsets.UTF_8), "gap.txt");
        harness.revise(accepted.getReviewId());
        FindingItem missing = harness.store.findFindings(accepted.getReviewId()).stream()
                .filter(item -> "liability-cap".equals(item.getCheckCode()))
                .filter(item -> item.getStatus() == CheckStatus.NOT_FOUND)
                .findFirst().orElseThrow();
        RevisionItem revision = harness.store.findRevisions(accepted.getReviewId()).stream()
                .filter(item -> missing.getFindingId().equals(item.getFindingId()))
                .findFirst().orElseThrow();
        assertNull(revision.getTarget().getClauseId());
        assertEquals(InsertionAnchorType.DOCUMENT_END, revision.getTarget().getAnchorType());
        assertTrue(revision.getFlags().contains(RevisionFlag.PLACEMENT_REVIEW_REQUIRED));
        assertEquals("", revision.getTarget().getOriginalText());
    }

    @Test
    void redeliveryAfterSendingOrFailureStillProducesOneSet() {
        Harness harness = harness(false);
        ContractRepository.StoredDocument stored = harness.upload(
                "付款期限为九十日。".getBytes(StandardCharsets.UTF_8), "once.txt");
        ReviewAccepted accepted = harness.review(stored);
        int findings = harness.store.findFindings(accepted.getReviewId()).size();
        String key = accepted.getReviewId() + ":" + ReviewStage.JUDGED.getCode() + ":"
                + stored.detail().getContentSha256();
        ReviewDetail review = harness.reviews.get(accepted.getReviewId(), ACCOUNT);
        assertTrue(harness.store.updateReviewJobStatus(key, ReviewJobStatus.SENT, ReviewJobStatus.SENDING));
        harness.reviews.dispatch(review, ReviewStage.JUDGED, stored.detail().getContentSha256());
        assertEquals(ReviewJobStatus.SENT, harness.store.findReviewJob(key).status());
        assertEquals(findings, harness.store.findFindings(accepted.getReviewId()).size());
        assertTrue(harness.store.updateReviewJobStatus(key, ReviewJobStatus.SENT, ReviewJobStatus.FAILED));
        harness.reviews.dispatch(review, ReviewStage.JUDGED, stored.detail().getContentSha256());
        assertEquals(ReviewJobStatus.SENT, harness.store.findReviewJob(key).status());
        assertEquals(findings, harness.store.findFindings(accepted.getReviewId()).size());
    }

    @Test
    void modelSuggestedArticleDoesNotEnterTheBasis() {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        String text = "赔偿不设上限。";
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", text, 0, text.length());
        var upload = new com.moonligh.contract.api.document.DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new com.moonligh.contract.api.document.DocumentDetail(), new byte[] {1}, text,
                List.of(clause.id())));
        store.saveClause(clause);
        store.saveLegalBasis(snapshot());
        var matter = matter(store.nextId());
        store.saveMatter(matter);
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        review.setMatterId(matter.getMatterId());
        store.saveReview(review);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("wilful-carveout"))
                .findFirst().orElseThrow();
        ClauseVerifier verifier = (code, question, body) -> new ExampleQuestionVerifier.Verdict(
                ModelRelation.VIOLATES, 0, body.length(), body, "999");
        new CheckJudge(store, verifier).run(review, store.findDocument(documentId), List.of(check));
        FindingItem finding = store.findFindings(review.getReviewId()).getFirst();
        assertNotNull(finding.getLegalBases());
        assertTrue(finding.getLegalBases().stream().noneMatch(basis -> "999".equals(basis.getArticleNumber())));
        assertEquals("506", finding.getLegalBases().getFirst().getArticleNumber());
    }

    @Test
    void modelTimeoutKeepsCellsAndRetryDoesNotDuplicateFindings() {
        Harness harness = harness(true);
        harness.verifierFail().set(true);
        ContractRepository.StoredDocument stored = harness.upload(
                "付款期限为三十日。".getBytes(StandardCharsets.UTF_8), "retry.txt");
        ReviewAccepted failed = harness.review(stored);
        assertEquals(ReviewStage.FAILED, failed.getStage());
        assertEquals("MODEL_UNAVAILABLE", harness.reviews.get(failed.getReviewId(), ACCOUNT).getFailure().getInternalReasonCode());
        assertFalse(harness.store.findCells(stored.upload().getDocumentId()).isEmpty());
        assertFalse(stored.clauseIds().isEmpty());
        harness.verifierFail().set(false);
        ReviewAccepted retried = harness.reviews.retry(failed.getReviewId(), ACCOUNT);
        assertEquals(ReviewStage.JUDGED, retried.getStage());
        int findings = harness.store.findFindings(failed.getReviewId()).size();
        ReviewDetail again = harness.store.findReview(failed.getReviewId());
        again.setStage(ReviewStage.FAILED);
        harness.store.saveReview(again);
        harness.reviews.retry(failed.getReviewId(), ACCOUNT);
        assertEquals(findings, harness.store.findFindings(failed.getReviewId()).size());
    }

    private static CreateSignOffRequest sign(Harness harness, long reviewId, boolean acknowledge) {
        CreateSignOffRequest request = new CreateSignOffRequest();
        request.setReviewId(reviewId);
        request.setDecision(SignOffDecision.APPROVE);
        request.setReviewPackageSha256(harness.reviews.get(reviewId, ACCOUNT).getReviewPackageSha256());
        request.setAcknowledgeRedLines(acknowledge);
        request.setComment(acknowledge ? "确认当前红线后继续谈" : "无红线");
        return request;
    }

    private static LegalBasisSnapshotDetail snapshot() {
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(21L);
        detail.setArticleNumber("506");
        detail.setDocumentName("示例法");
        detail.setOriginalText("示例条文");
        detail.setEffectiveDate(LocalDate.parse("2021-01-01"));
        detail.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        detail.setSourceVerification(SourceVerification.VERIFIED);
        detail.setContentSha256("abc");
        detail.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return detail;
    }

    private static com.moonligh.contract.api.matter.MatterDetail matter(long matterId) {
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("剩余项");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy(ACCOUNT);
        return matter;
    }

    private static Harness harness(boolean flakyModel) {
        InMemoryContractStore store = new InMemoryContractStore();
        long matterId = store.nextId();
        store.saveMatter(matter(matterId));
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        AtomicBoolean fail = new AtomicBoolean(false);
        ClauseVerifier verifier = (code, question, clause) -> fail.get() ? null : ExampleQuestionVerifier.verify(code, clause);
        ReviewService reviews = flakyModel
                ? new ReviewService(store, playbooks, mapper, verifier)
                : new ReviewService(store, playbooks, mapper);
        return new Harness(store, playbooks, reviews, new DocumentService(store), matterId, fail);
    }

    private record Harness(InMemoryContractStore store, PlaybookService playbooks, ReviewService reviews,
                           DocumentService documents, long matterId, AtomicBoolean verifierFail) {
        ContractRepository.StoredDocument upload(byte[] raw, String name) {
            String media = name.endsWith(".txt") ? "text/plain"
                    : "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            var uploaded = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                    new MockMultipartFile("file", name, media, raw));
            return store.findDocument(uploaded.getDocumentId());
        }

        ReviewAccepted review(byte[] raw, String name) {
            return review(upload(raw, name));
        }

        ReviewAccepted review(ContractRepository.StoredDocument stored) {
            CreateReviewRequest request = new CreateReviewRequest();
            request.setMatterId(matterId);
            request.setDocumentId(stored.upload().getDocumentId());
            request.setPlaybookCode("example-sale");
            request.setPlaybookVersion(1);
            return reviews.create(request, ACCOUNT);
        }

        void revise(long reviewId) {
            CreateRevisionsRequest revisions = new CreateRevisionsRequest();
            revisions.setReviewId(reviewId);
            reviews.createRevisions(revisions, ACCOUNT);
        }
    }
}
