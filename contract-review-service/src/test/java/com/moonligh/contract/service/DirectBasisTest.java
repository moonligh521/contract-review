package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.BasisType;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** 法律合规风险没有直接依据时降为证据不足；有直接依据时原文、版本和哈希与快照一致。 */
class DirectBasisTest {

    @Test
    void riskWithoutDirectBasisBecomesInsufficient() {
        FindingItem finding = judge(BasisType.SUPPORTING);
        assertEquals(CheckStatus.INSUFFICIENT_EVIDENCE, finding.getStatus());
        assertNotEquals(CheckStatus.RISK, finding.getStatus());
        assertEquals("待核法律风险", finding.getLegalBases().getFirst().getApplicabilityExplanation());
    }

    @Test
    void directBasisKeepsTheSnapshotTextVersionAndHash() {
        FindingItem finding = judge(BasisType.DIRECT);
        assertEquals(CheckStatus.RISK, finding.getStatus());
        FindingLegalBasisItem basis = finding.getLegalBases().getFirst();
        assertEquals(BasisType.DIRECT, basis.getBasisType());
        assertEquals("示例条文", basis.getOriginalText());
        assertEquals("v1", basis.getVersionNo());
        assertEquals("snapshot-hash", basis.getContentSha256());
    }

    private static FindingItem judge(BasisType basisType) {
        InMemoryContractStore store = new InMemoryContractStore();
        String text = "赔偿不设上限。";
        long documentId = store.nextId();
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", text, 0, text.length());
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, text, List.of(clause.id())));
        store.saveClause(clause);
        store.saveLegalBasis(snapshot());
        var matter = new com.moonligh.contract.api.matter.MatterDetail();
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
        check.getLegalBasisRefs().getFirst().setBasisType(basisType);
        new CheckJudge(store).run(review, store.findDocument(documentId), List.of(check));
        return store.findFindings(review.getReviewId()).getFirst();
    }

    private static LegalBasisSnapshotDetail snapshot() {
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(21L);
        detail.setArticleNumber("506");
        detail.setDocumentName("示例法");
        detail.setVersionNo("v1");
        detail.setOriginalText("示例条文");
        detail.setEffectiveDate(LocalDate.parse("2021-01-01"));
        detail.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        detail.setSourceVerification(SourceVerification.VERIFIED);
        detail.setContentSha256("snapshot-hash");
        detail.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return detail;
    }
}
