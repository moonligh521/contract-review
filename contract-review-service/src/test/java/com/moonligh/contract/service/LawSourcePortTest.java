package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 带来源地址但缺版本的快照不能写成已核法律风险。 */
class LawSourcePortTest {

    @Test
    void sourcedSnapshotWithoutVersionStaysInsufficient() {
        FindingItem finding = new FindingItem();
        finding.setStatus(CheckStatus.RISK);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("wilful-carveout"))
                .findFirst().orElseThrow();
        LegalBasisSnapshotDetail snapshot = new LegalBasisSnapshotDetail();
        snapshot.setSnapshotId(9L);
        snapshot.setDocumentName("中华人民共和国民法典");
        snapshot.setArticleNumber("506");
        snapshot.setOriginalText("合同中的下列免责条款无效：");
        snapshot.setEffectiveDate(LocalDate.parse("2021-01-01"));
        snapshot.setSourceUrl("https://www.spp.gov.cn/spp/ssmfdyflvdtpgz/202008/t20200831_478413.shtml");
        snapshot.setSourceVerification(SourceVerification.VERIFIED);
        snapshot.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        CheckJudge.bindLegalBasis(finding, check, List.of(snapshot), null,
                LocalDate.parse("2026-01-01"), "赔偿不设上限。");
        assertEquals(CheckStatus.INSUFFICIENT_EVIDENCE, finding.getStatus());
        assertTrue(finding.getLegalBases() == null || finding.getLegalBases().isEmpty());
    }
}
