package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.CoverageStatus;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.EntityValueType;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 同一检查里通过、风险和证据不足都留下，检查为风险，覆盖不完整。 */
class MixedCoverageTest {

    @Test
    void passRiskAndInsufficientStayTogether() {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        ContractRepository.Clause pass = clause(store, documentId, "c0001", "三十日。", 0);
        ContractRepository.Clause risk = clause(store, documentId, "c0002", "九十日。", 4);
        ContractRepository.Clause conflict = clause(store, documentId, "c0003", "期限冲突。", 8);
        String text = pass.text() + risk.text() + conflict.text();
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, text,
                List.of(pass.id(), risk.id(), conflict.id())));
        store.saveClause(pass);
        store.saveClause(risk);
        store.saveClause(conflict);
        cell(store, pass, new BigDecimal("30"), EntitySource.PARSER);
        cell(store, risk, new BigDecimal("90"), EntitySource.PARSER);
        cell(store, conflict, new BigDecimal("90"), EntitySource.PARSER);
        cell(store, conflict, new BigDecimal("30"), EntitySource.MODEL);

        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        store.saveReview(review);
        CheckDefinitionDto check = SalePlaybook.rules().stream()
                .filter(rule -> rule.getCheckCode().equals("payment-days"))
                .findFirst().orElseThrow();
        new CheckJudge(store).run(review, store.findDocument(documentId), List.of(check));

        List<FindingItem> findings = store.findFindings(review.getReviewId());
        assertEquals(1, findings.stream().filter(item -> item.getStatus() == CheckStatus.RISK).count());
        assertEquals(1, findings.stream().filter(item -> item.getStatus() == CheckStatus.INSUFFICIENT_EVIDENCE).count());
        assertEquals(CheckStatus.RISK, store.findChecks(review.getReviewId()).getFirst().getStatus());
        assertEquals(CoverageStatus.INCOMPLETE, store.findChecks(review.getReviewId()).getFirst().getCoverageStatus());
    }

    private static ContractRepository.Clause clause(InMemoryContractStore store, long documentId, String code,
                                                    String text, int start) {
        return new ContractRepository.Clause(store.nextId(), documentId, code, text, start, start + text.length());
    }

    private static void cell(InMemoryContractStore store, ContractRepository.Clause clause, BigDecimal days,
                             EntitySource source) {
        store.saveCell(new ContractRepository.Cell(store.nextId(), clause.documentId(), clause.id(),
                EntityType.PAYMENT_PERIOD_DAYS, source, EntityCellStatus.SINGLE_SOURCE,
                EntityValueType.NUMBER, null, days, null, null, days.toPlainString(),
                clause.start(), clause.end()));
    }
}
