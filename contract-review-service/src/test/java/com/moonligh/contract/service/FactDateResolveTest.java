package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.enums.TemporalApplicability;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** 发现的事实日期优先于事项日期；两边都没有时记为需补充事实。 */
class FactDateResolveTest {

    @Test
    void eachFindingUsesItsOwnFactDateAheadOfTheMatterDate() {
        LegalBasisSnapshotDetail older = snapshot(20L, LocalDate.parse("2020-01-01"));
        LegalBasisSnapshotDetail later = snapshot(21L, LocalDate.parse("2021-01-01"));
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("wilful-carveout"))
                .findFirst().orElseThrow();
        LocalDate matterDate = LocalDate.parse("2026-01-01");

        FindingItem signed = new FindingItem();
        signed.setStatus(CheckStatus.RISK);
        CheckJudge.bindLegalBasis(signed, check, List.of(older, later),
                LocalDate.parse("2020-06-01"), matterDate, "");
        FindingItem changed = new FindingItem();
        changed.setStatus(CheckStatus.RISK);
        CheckJudge.bindLegalBasis(changed, check, List.of(older, later),
                LocalDate.parse("2022-01-01"), matterDate, "");

        assertEquals(LocalDate.parse("2020-06-01"), signed.getFactDate());
        assertEquals(older.getSnapshotId(), signed.getLegalBases().getFirst().getSnapshotId());
        assertEquals(CheckStatus.RISK, signed.getStatus());
        assertEquals(LocalDate.parse("2022-01-01"), changed.getFactDate());
        assertEquals(later.getSnapshotId(), changed.getLegalBases().getFirst().getSnapshotId());
        assertEquals(later.getSnapshotId(),
                LegalBasisResolver.applicable(List.of(older, later), "506",
                        LegalBasisResolver.behaviorDate(null, matterDate)).getSnapshotId());
    }

    @Test
    void missingBehaviorDateStaysNeedsFactAndDoesNotAttachASnapshot() {
        InMemoryContractStore store = new InMemoryContractStore();
        store.saveLegalBasis(snapshot(21L, LocalDate.parse("2021-01-01")));
        long documentId = store.nextId();
        String text = "赔偿不设上限。";
        ContractRepository.Clause clause = new ContractRepository.Clause(
                store.nextId(), documentId, "c0001", text, 0, text.length());
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, text, List.of(clause.id())));
        store.saveClause(clause);
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        store.saveReview(review);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("wilful-carveout"))
                .findFirst().orElseThrow();
        new CheckJudge(store).run(review, store.findDocument(documentId), List.of(check));

        List<FindingItem> findings = store.findFindings(review.getReviewId());
        assertEquals(1, findings.size());
        assertEquals(CheckStatus.INSUFFICIENT_EVIDENCE, findings.getFirst().getStatus());
        assertNull(findings.getFirst().getFactDate());
        assertEquals(TemporalApplicability.NEEDS_FACT,
                findings.getFirst().getLegalBases().getFirst().getTemporalApplicability());
        assertNull(findings.getFirst().getLegalBases().getFirst().getSnapshotId());
        assertEquals("待核法律风险",
                findings.getFirst().getLegalBases().getFirst().getApplicabilityExplanation());
    }

    private static LegalBasisSnapshotDetail snapshot(long id, LocalDate effective) {
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(id);
        detail.setArticleNumber("506");
        detail.setDocumentName("示例法");
        detail.setOriginalText("示例条文");
        detail.setEffectiveDate(effective);
        detail.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        detail.setSourceVerification(SourceVerification.VERIFIED);
        detail.setContentSha256("abc");
        detail.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return detail;
    }
}
