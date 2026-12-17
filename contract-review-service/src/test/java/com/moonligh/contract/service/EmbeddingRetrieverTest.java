package com.moonligh.contract.service;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.CoverageMode;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.Gate;
import com.moonligh.contract.api.enums.Matcher;
import com.moonligh.contract.api.enums.ModelRelation;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.Severity;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 嵌入检索在词面漏掉同义条款时仍能召回，并且不超过八条。 */
class EmbeddingRetrieverTest {

    private static final String QUESTION = "逾期未书面异议则视为接收完成";
    private static final String HINT = "验收专用词";
    private static final int CANDIDATE_CAP = 8;

    @Test
    void twoHitsBeatOverlapAndSwitchDefault() {
        String hinted = HINT + "。" + QUESTION + "。";
        String similar = QUESTION + "。";
        List<FindingItem> findings = judge(List.of(hinted, similar));
        assertEquals(2, findings.size());
        assertTrue(findings.stream().allMatch(item -> item.getStatus() == CheckStatus.RISK));
        assertTrue(quotes(findings).contains(hinted));
        assertTrue(quotes(findings).contains(similar));

        List<String> many = new ArrayList<>();
        many.add(hinted);
        for (int index = 1; index < CANDIDATE_CAP; index++) {
            many.add(QUESTION + "。");
        }
        many.add("甲乙双方按附件办理。");
        many.add("本合同一式两份。");
        assertEquals(CANDIDATE_CAP, judge(many).size());
    }

    @Test
    void worseRecallKeepsOverlap() {
        String hinted = HINT + "。";
        String similar = QUESTION + "。";
        List<FindingItem> findings = judge(List.of(hinted, similar));
        assertEquals(1, findings.size());
        assertEquals(CheckStatus.RISK, findings.getFirst().getStatus());
        assertEquals(hinted, findings.getFirst().getEvidence().getQuote());
    }

    private static List<String> quotes(List<FindingItem> findings) {
        List<String> quotes = new ArrayList<>();
        for (FindingItem finding : findings) {
            quotes.add(finding.getEvidence().getQuote());
        }
        return quotes;
    }

    private static List<FindingItem> judge(List<String> texts) {
        InMemoryContractStore store = new InMemoryContractStore();
        long documentId = store.nextId();
        List<Long> clauseIds = new ArrayList<>();
        StringBuilder canonical = new StringBuilder();
        for (int index = 0; index < texts.size(); index++) {
            String text = texts.get(index);
            int start = canonical.length();
            canonical.append(text).append('\n');
            ContractRepository.Clause clause = new ContractRepository.Clause(
                    store.nextId(), documentId, "c" + index, text, start, start + text.length());
            store.saveClause(clause);
            clauseIds.add(clause.id());
        }
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(documentId);
        store.saveDocument(new ContractRepository.StoredDocument(
                upload, new DocumentDetail(), new byte[] {1}, canonical.toString(), clauseIds));
        ReviewDetail review = new ReviewDetail();
        review.setReviewId(store.nextId());
        store.saveReview(review);
        new CheckJudge(store, (code, question, body) ->
                new ExampleQuestionVerifier.Verdict(ModelRelation.VIOLATES, 0, body.length(), body))
                .run(review, store.findDocument(documentId), List.of(check()));
        return store.findFindings(review.getReviewId());
    }

    private static CheckDefinitionDto check() {
        CheckDefinitionDto check = new CheckDefinitionDto();
        check.setCheckCode("embed-sample");
        check.setGate(Gate.PERFORMANCE);
        check.setMatcher(Matcher.RETRIEVE_THEN_VERIFY);
        check.setCoverageMode(CoverageMode.RETRIEVAL);
        check.setRiskType(RiskType.COMMERCIAL);
        check.setRequired(false);
        check.setSeverity(Severity.MEDIUM);
        check.setRedLine(false);
        check.setAction(FindingAction.COMMENT);
        check.setHints(List.of(HINT));
        check.setVerifyQuestion(QUESTION);
        check.setPreferredText(QUESTION);
        return check;
    }
}
