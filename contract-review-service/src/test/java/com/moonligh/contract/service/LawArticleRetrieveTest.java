package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.FindingLegalBasisItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 法条检索只从已发布且已核验的快照召回。未命中不写快照。 */
class LawArticleRetrieveTest {

    @Test
    void noHitStaysInsufficient() {
        FindingItem missing = judge("赔偿不设上限。", null, new LegalBasisSnapshotDetail[0]);
        assertEquals(CheckStatus.INSUFFICIENT_EVIDENCE, missing.getStatus());
        assertEquals(FindingAction.COMMENT, missing.getAction());
        assertTrue(snapshotId(missing) == null);

        LegalBasisSnapshotDetail unrelated = published("506", "另一版示例");
        FindingItem noOverlap = judge("赔偿不设上限。", null, unrelated);
        assertEquals(CheckStatus.INSUFFICIENT_EVIDENCE, noOverlap.getStatus());
        assertEquals(FindingAction.COMMENT, noOverlap.getAction());
        assertTrue(snapshotId(noOverlap) == null);
    }

    @Test
    void overlapWithoutArticleNumberAttachesSnapshot() {
        LegalBasisSnapshotDetail snapshot = published("506", "示例条文");
        FindingItem finding = judge("赔偿不设上限。示例条文", null, snapshot);
        assertEquals(CheckStatus.RISK, finding.getStatus());
        assertEquals(snapshot.getSnapshotId(), snapshotId(finding));
        assertEquals(SourceVerification.VERIFIED, finding.getLegalBases().getFirst().getSourceVerification());
    }

    @Test
    void pinnedArticleRejectsOtherNumber() {
        LegalBasisSnapshotDetail pinned = published("506", "另一版示例");
        pinned.setSnapshotId(41L);
        LegalBasisSnapshotDetail other = published("999", "示例条文");
        other.setSnapshotId(42L);
        FindingItem finding = judge("赔偿不设上限。示例条文", "506", pinned, other);
        assertEquals(pinned.getSnapshotId(), snapshotId(finding));
        assertEquals(CheckStatus.RISK, finding.getStatus());
    }

    private static FindingItem judge(String clauseText, String articleNumber,
                                     LegalBasisSnapshotDetail... snapshots) {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", clauseText, 0, clauseText.length());
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, clauseText, List.of(clause.id())));
        store.saveClause(clause);
        if (snapshots != null) {
            for (LegalBasisSnapshotDetail snapshot : snapshots) {
                if (snapshot != null) {
                    store.saveLegalBasis(snapshot);
                }
            }
        }
        MatterDetail matter = new MatterDetail();
        matter.setMatterId(store.nextId());
        matter.setLegalAsOfDate(LocalDate.parse("2026-01-01"));
        store.saveMatter(matter);
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        review.setMatterId(matter.getMatterId());
        store.saveReview(review);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("wilful-carveout"))
                .findFirst().orElseThrow();
        String previous = check.getLegalBasisRefs().getFirst().getArticleNumber();
        check.getLegalBasisRefs().getFirst().setArticleNumber(articleNumber);
        try {
            new CheckJudge(store).run(review, store.findDocument(documentId), List.of(check));
        } finally {
            check.getLegalBasisRefs().getFirst().setArticleNumber(previous);
        }
        return store.findFindings(review.getReviewId()).getFirst();
    }

    private static LegalBasisSnapshotDetail published(String articleNumber, String originalText) {
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(31L);
        detail.setArticleNumber(articleNumber);
        detail.setDocumentName("中华人民共和国民法典");
        detail.setVersionNo("v1");
        detail.setOriginalText(originalText);
        detail.setEffectiveDate(LocalDate.parse("2021-01-01"));
        detail.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        detail.setSourceVerification(SourceVerification.VERIFIED);
        detail.setContentSha256("snapshot-hash");
        detail.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return detail;
    }

    private static Long snapshotId(FindingItem finding) {
        if (finding.getLegalBases() == null || finding.getLegalBases().isEmpty()) {
            return null;
        }
        FindingLegalBasisItem basis = finding.getLegalBases().getFirst();
        return basis.getSnapshotId();
    }
}
