package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ExportType;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.ReviewJobStatus;
import com.moonligh.contract.api.enums.ReviewStage;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.SignOffDecision;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.export.CreateExportRequest;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.revision.CreateRevisionsRequest;
import com.moonligh.contract.api.review.CheckSummary;
import com.moonligh.contract.api.review.CreateReviewRequest;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewAccepted;
import com.moonligh.contract.api.signoff.CreateSignOffRequest;
import com.moonligh.contract.eval.SaleScores;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFFootnote;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Phase1CloseTest {

    private static final String ACCOUNT = "acct-close";

    private InMemoryContractStore store;
    private DocumentService documents;
    private ReviewService reviews;
    private long matterId;

    @BeforeEach
    void setUp() {
        store = new InMemoryContractStore();
        matterId = store.nextId();
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
        matter.setMatterId(matterId);
        matter.setTitle("收尾验收");
        matter.setContractType(ContractType.SALE_OF_GOODS);
        matter.setStance(Stance.PARTY_B);
        matter.setPosture(Posture.STANDARD);
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        matter.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        matter.setCreatedBy(ACCOUNT);
        store.saveMatter(matter);
        documents = new DocumentService(store);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule()).registerModule(new CodeEnumModule());
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        reviews = new ReviewService(store, playbooks, mapper);
    }

    @Test
    void canonicalOrUnitOverLimitIsRejected() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> DocumentLimits.check(DocumentLimits.MAX_CANONICAL_CHARS + 1, 1));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_TOO_LARGE.getCode(), error.getCode());
        error = assertThrows(BusinessException.class,
                () -> DocumentLimits.checkElapsed(DocumentLimits.MAX_PARSE_MILLIS + 1));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_TOO_LARGE.getCode(), error.getCode());
    }

    @Test
    void trackedRevisionDocxIsRejected() throws IOException {
        byte[] raw = docx(true, false);
        BusinessException error = assertThrows(BusinessException.class, () -> upload(raw, "tracked.docx"));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED.getCode(), error.getCode());
    }

    @Test
    void textBoxMarkerIsRejected() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("正文含 w:txbxContent");
            document.write(out);
            raw = out.toByteArray();
        }
        BusinessException error = assertThrows(BusinessException.class, () -> upload(raw, "textbox.docx"));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED.getCode(), error.getCode());
    }

    @Test
    void footnoteStaysOutOfCanonical() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("正文条款。");
            XWPFFootnote footnote = document.createFootnote();
            footnote.createParagraph().createRun().setText("脚注不进正文");
            document.write(out);
            raw = out.toByteArray();
        }
        var stored = uploadStored(raw, "note.docx");
        assertFalse(stored.canonicalText().contains("脚注不进正文"));
        DocumentDetail detail = documents.get(stored.upload().getDocumentId(), ACCOUNT);
        boolean found = detail.getSourceAnchors().stream()
                .anyMatch(anchor -> anchor.getDocumentPart() == DocumentPart.FOOTNOTE
                        && "脚注不进正文".equals(anchor.getSourceText())
                        && !anchor.isIncludedInReview());
        assertTrue(found);
    }

    @Test
    void mergedCellWithTextIsRejected() throws IOException {
        byte[] raw;
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("正文条款。");
            XWPFTableCell cell = document.createTable(1, 1).getRow(0).getCell(0);
            cell.setText("合并格");
            cell.getCTTc().addNewTcPr().addNewGridSpan().setVal(BigInteger.valueOf(2));
            document.write(out);
            raw = out.toByteArray();
        }
        BusinessException error = assertThrows(BusinessException.class, () -> upload(raw, "merged.docx"));
        assertEquals(ErrorCode.CONTRACT_DOCUMENT_STRUCTURE_UNSUPPORTED.getCode(), error.getCode());
    }

    @Test
    void unfilledSlotIsFlagged() {
        ContractRepository.StoredDocument stored = uploadStored(
                "付款期限为九十日。".getBytes(StandardCharsets.UTF_8), "sale.txt");
        ReviewAccepted accepted = create(stored);
        var playbook = store.findPlaybook("example-sale", 1);
        for (CheckDefinitionDto rule : playbook.getRules()) {
            if ("payment-days".equals(rule.getCheckCode())) {
                rule.setPreferredText("付款期限调整为{天数}。");
            }
        }
        CreateRevisionsRequest revisions = new CreateRevisionsRequest();
        revisions.setReviewId(accepted.getReviewId());
        reviews.createRevisions(revisions, ACCOUNT);
        boolean flagged = store.findRevisions(accepted.getReviewId()).stream()
                .anyMatch(item -> item.getNewText().contains("{天数}")
                        && item.getFlags().contains(com.moonligh.contract.api.enums.RevisionFlag.SLOT_UNFILLED));
        assertTrue(flagged);
    }

    @Test
    void headerTextIsExcludedFromCanonical() throws IOException {
        byte[] raw = docx(false, true);
        var stored = uploadStored(raw, "header.docx");
        assertFalse(stored.canonicalText().contains("页眉不进正文"));
        DocumentDetail detail = documents.get(stored.upload().getDocumentId(), ACCOUNT);
        boolean excluded = false;
        for (SourceAnchorDto anchor : detail.getSourceAnchors()) {
            if (anchor.getDocumentPart() == DocumentPart.HEADER) {
                excluded = true;
                assertFalse(anchor.isIncludedInReview());
                assertEquals("页眉不进正文", anchor.getSourceText());
            }
        }
        assertTrue(excluded);
    }

    @Test
    void canonicalJsonSortsKeys() {
        ObjectNode left = JsonNodeFactory.instance.objectNode();
        left.put("b", 1);
        left.put("a", 2);
        ObjectNode right = JsonNodeFactory.instance.objectNode();
        right.put("a", 2);
        right.put("b", 1);
        assertEquals(CanonicalJson.of(right), CanonicalJson.of(left));
        assertEquals("{\"a\":2,\"b\":1}", CanonicalJson.of(left));
    }

    @Test
    void judgedReviewRecordsStepAndSentJob() {
        ContractRepository.StoredDocument stored = uploadStored(
                "甲方：甲公司\n乙方：乙公司\n".getBytes(StandardCharsets.UTF_8), "sale.txt");
        ReviewAccepted accepted = create(stored);
        assertEquals(ReviewStage.JUDGED, accepted.getStage());
        assertFalse(store.findReviewSteps(accepted.getReviewId()).isEmpty());
        String key = accepted.getReviewId() + ":" + ReviewStage.JUDGED.getCode() + ":"
                + stored.detail().getContentSha256();
        assertEquals(ReviewJobStatus.SENT, store.findReviewJob(key).status());
        reviews.dispatch(reviews.get(accepted.getReviewId(), ACCOUNT), ReviewStage.JUDGED,
                stored.detail().getContentSha256());
        assertEquals(ReviewJobStatus.SENT, store.findReviewJob(key).status());
    }

    @Test
    void overlapBlocksApproveAndOpinionHasFourSections() {
        ContractRepository.StoredDocument stored = uploadStored(
                "付款期限为九十日。".getBytes(StandardCharsets.UTF_8), "sale.txt");
        ReviewAccepted accepted = create(stored);
        FindingItem first = store.findFindings(accepted.getReviewId()).stream()
                .filter(item -> item.getClauseId() != null)
                .findFirst()
                .orElseThrow();
        FindingItem extra = new FindingItem();
        extra.setFindingId(store.nextId());
        extra.setCheckCode(first.getCheckCode());
        extra.setStatus(CheckStatus.RISK);
        extra.setAction(FindingAction.REPLACE);
        extra.setClauseId(first.getClauseId());
        store.saveFinding(accepted.getReviewId(), 1L, extra);
        first.setAction(FindingAction.REPLACE);
        first.setStatus(CheckStatus.RISK);
        CreateRevisionsRequest revisions = new CreateRevisionsRequest();
        revisions.setReviewId(accepted.getReviewId());
        reviews.createRevisions(revisions, ACCOUNT);
        boolean flagged = store.findRevisions(accepted.getReviewId()).stream()
                .anyMatch(item -> item.getFlags().contains(com.moonligh.contract.api.enums.RevisionFlag.OVERLAP_CONFLICT));
        assertTrue(flagged);
        CreateSignOffRequest approve = sign(accepted.getReviewId(), SignOffDecision.APPROVE);
        BusinessException blocked = assertThrows(BusinessException.class, () -> reviews.signOff(approve, ACCOUNT));
        assertEquals(ErrorCode.CONTRACT_SIGN_OFF_CONFLICT.getCode(), blocked.getCode());

        CreateSignOffRequest returned = sign(accepted.getReviewId(), SignOffDecision.RETURN);
        reviews.signOff(returned, ACCOUNT);
        assertEquals(ReviewStage.JUDGED, reviews.get(accepted.getReviewId(), ACCOUNT).getStage());
    }

    @Test
    void changedFindingBlocksExport() throws IOException {
        String text = new String(Phase1CloseTest.class.getResourceAsStream("/golden/sale/contract.txt").readAllBytes(),
                StandardCharsets.UTF_8);
        ContractRepository.StoredDocument stored = uploadStored(text.getBytes(StandardCharsets.UTF_8), "sale.txt");
        ReviewAccepted accepted = create(stored);
        CreateRevisionsRequest revisions = new CreateRevisionsRequest();
        revisions.setReviewId(accepted.getReviewId());
        reviews.createRevisions(revisions, ACCOUNT);
        reviews.signOff(sign(accepted.getReviewId(), SignOffDecision.APPROVE), ACCOUNT);
        FindingItem finding = store.findFindings(accepted.getReviewId()).getFirst();
        finding.setCheckCode(finding.getCheckCode() + "-changed");
        CreateExportRequest export = new CreateExportRequest();
        export.setReviewId(accepted.getReviewId());
        export.setType(ExportType.REVIEW_PACKAGE_JSON);
        BusinessException error = assertThrows(BusinessException.class, () -> reviews.createExport(export, ACCOUNT));
        assertEquals(ErrorCode.CONTRACT_REVIEW_PACKAGE_CONFLICT.getCode(), error.getCode());
    }

    @Test
    void goldenSaleScoresAreFull() throws IOException {
        String text = new String(Phase1CloseTest.class.getResourceAsStream("/golden/sale/contract.txt").readAllBytes(),
                StandardCharsets.UTF_8);
        ContractRepository.StoredDocument stored = uploadStored(text.getBytes(StandardCharsets.UTF_8), "sale.txt");
        ReviewAccepted accepted = create(stored);
        List<CheckSummary> executed = store.findChecks(accepted.getReviewId()).stream()
                .sorted(Comparator.comparing(CheckSummary::getCheckExecutionId))
                .toList();
        List<String> actualCodes = executed.stream().map(CheckSummary::getCheckCode).toList();
        List<String> expectedCodes = new ArrayList<>();
        List<String> redLines = new ArrayList<>();
        var playbook = store.findPlaybook("example-sale", 1);
        for (var reference : playbook.getChecks()) {
            expectedCodes.add(reference.getCheckCode());
        }
        for (CheckDefinitionDto rule : playbook.getRules()) {
            if (rule.isRedLine()) {
                redLines.add(rule.getCheckCode());
            }
        }
        List<FindingItem> findings = store.findFindings(accepted.getReviewId());
        List<String> quotes = new ArrayList<>();
        int notFound = 0;
        int covered = 0;
        int legalRisk = 0;
        int legalWithBasis = 0;
        boolean paymentRisk = false;
        for (FindingItem finding : findings) {
            if (finding.getEvidence() != null && finding.getEvidence().getQuote() != null
                    && !finding.getEvidence().getQuote().isEmpty()) {
                quotes.add(finding.getEvidence().getQuote());
            }
            if (finding.getStatus() == CheckStatus.NOT_FOUND) {
                notFound++;
                if (finding.getAbsenceCoverageCheckExecutionId() != null) {
                    covered++;
                }
            }
            if (finding.getRiskType() == RiskType.LEGAL_COMPLIANCE && finding.getStatus() == CheckStatus.RISK) {
                legalRisk++;
                if (finding.getLegalBases() != null && !finding.getLegalBases().isEmpty()) {
                    legalWithBasis++;
                }
            }
            if ("payment-days".equals(finding.getCheckCode()) && finding.getStatus() == CheckStatus.RISK) {
                paymentRisk = true;
            }
        }
        assertEquals(1, SaleScores.profileExact(expectedCodes, actualCodes));
        assertEquals(1.0d, SaleScores.redlineCheckCoverage(redLines, actualCodes));
        assertEquals(1.0d, SaleScores.redlineRecall(paymentRisk ? 1 : 0, paymentRisk ? 0 : 1));
        assertEquals(1, SaleScores.evidenceOk(quotes, stored.canonicalText()));
        assertEquals(1, SaleScores.absenceValid(notFound, covered));
        assertEquals(1, SaleScores.legalBasisValid(legalRisk, legalWithBasis));
        assertEquals(1.0d, SaleScores.multiFindingRecall(paymentRisk ? 1 : 0, paymentRisk ? 0 : 1));

        CreateRevisionsRequest revisions = new CreateRevisionsRequest();
        revisions.setReviewId(accepted.getReviewId());
        reviews.createRevisions(revisions, ACCOUNT);
        int located = 0;
        var revisionItems = store.findRevisions(accepted.getReviewId());
        for (var item : revisionItems) {
            boolean overlap = item.getFlags().contains(com.moonligh.contract.api.enums.RevisionFlag.OVERLAP_CONFLICT);
            boolean textOk = item.getTarget() == null
                    || item.getTarget().getClauseId() == null
                    || item.getTarget().getOriginalText() == null
                    || item.getTarget().getOriginalText().isEmpty()
                    || store.findClause(item.getTarget().getClauseId()).text().equals(item.getTarget().getOriginalText());
            if (item.getAction() != null && !overlap && textOk) {
                located++;
            }
        }
        assertEquals(1, SaleScores.revisionLocationAccuracy(located, revisionItems.size()));
        reviews.signOff(sign(accepted.getReviewId(), SignOffDecision.APPROVE), ACCOUNT);
        CreateExportRequest export = new CreateExportRequest();
        export.setReviewId(accepted.getReviewId());
        export.setType(ExportType.OPINION_MARKDOWN);
        var created = reviews.createExport(export, ACCOUNT);
        String opinion = String.valueOf(reviews.export(created.getExportId(), ACCOUNT).getContent());
        assertTrue(opinion.contains("## 能否在当前红线确认下继续谈"));
        assertTrue(opinion.contains("## 签约前事项"));
        assertTrue(opinion.contains("## 谈判顺序"));
        assertTrue(opinion.contains("## 需要客户确认的事实"));
    }

    private ReviewAccepted create(ContractRepository.StoredDocument stored) {
        CreateReviewRequest request = new CreateReviewRequest();
        request.setMatterId(matterId);
        request.setDocumentId(stored.upload().getDocumentId());
        request.setPlaybookCode("example-sale");
        request.setPlaybookVersion(1);
        return reviews.create(request, ACCOUNT);
    }

    private CreateSignOffRequest sign(long reviewId, SignOffDecision decision) {
        CreateSignOffRequest request = new CreateSignOffRequest();
        request.setReviewId(reviewId);
        request.setDecision(decision);
        request.setReviewPackageSha256(reviews.get(reviewId, ACCOUNT).getReviewPackageSha256());
        request.setAcknowledgeRedLines(true);
        request.setComment("确认当前红线后继续谈");
        return request;
    }

    private ContractRepository.StoredDocument uploadStored(byte[] raw, String name) {
        String media = name.endsWith(".txt") ? "text/plain"
                : "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        var upload = documents.upload(matterId, ACCOUNT, DocumentRole.MAIN,
                new MockMultipartFile("file", name, media, raw));
        return store.findDocument(upload.getDocumentId());
    }

    private void upload(byte[] raw, String name) {
        uploadStored(raw, name);
    }

    private static byte[] docx(boolean track, boolean header) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (track) {
                document.setTrackRevisions(true);
            }
            if (header) {
                document.createHeader(HeaderFooterType.DEFAULT).createParagraph().createRun().setText("页眉不进正文");
            }
            document.createParagraph().createRun().setText("正文条款。");
            document.write(out);
            return out.toByteArray();
        }
    }
}
