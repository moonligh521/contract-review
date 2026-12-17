package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.BasisType;
import com.moonligh.contract.api.enums.CoverageMode;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.Gate;
import com.moonligh.contract.api.enums.Matcher;
import com.moonligh.contract.api.enums.PredicateOp;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.Severity;
import com.moonligh.contract.api.playbook.ApplicabilitySpecDto;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.playbook.CheckReferenceDto;
import com.moonligh.contract.api.playbook.DeterministicPredicateDto;
import com.moonligh.contract.api.playbook.PlaybookLegalBasisRefDto;

import java.util.List;

/** example-sale 版本 1 的 11 条检查。顺序就是执行顺序。 */
final class SalePlaybook {
    private SalePlaybook() {
    }

    static List<CheckDefinitionDto> rules() {
        return List.of(
                deterministic("party-name-stable", Gate.SUBJECT, RiskType.TEXTUAL, true,
                        Severity.HIGH, true, FindingAction.COMMENT,
                        predicate(EntityType.PARTY_NAME, PredicateOp.PRESENT, null), null,
                        "甲方名称和乙方名称在全文各处必须各自一致。"),
                retrieve("price-and-tax", Gate.PERFORMANCE, RiskType.COMMERCIAL, true,
                        CoverageMode.FULL_SCAN, Severity.HIGH, true, FindingAction.COMMENT,
                        List.of("价款", "含税", "币种"),
                        "该条款若同时写明币种、是否含税、以及至少一处支付节点，算已达到；三者缺任一，算偏离；条款不谈价款，算不是本条。",
                        "价款应写明币种、是否含税和支付节点。", null),
                deterministic("payment-days", Gate.PERFORMANCE, RiskType.COMMERCIAL, true,
                        Severity.HIGH, true, FindingAction.REPLACE,
                        predicate(EntityType.PAYMENT_PERIOD_DAYS, PredicateOp.LE, 30), null,
                        "付款期限调整为三十日。"),
                retrieve("acceptance-deemed", Gate.PERFORMANCE, RiskType.PERFORMANCE, true,
                        CoverageMode.RETRIEVAL, Severity.MEDIUM, false, FindingAction.INSERT,
                        List.of("验收"),
                        "是否写明逾期未书面异议则视为验收。",
                        "买受人应在收货后7日内提出书面异议，逾期视为验收。", null),
                retrieve("title-retention", Gate.PERFORMANCE, RiskType.COMMERCIAL, true,
                        CoverageMode.RETRIEVAL, Severity.HIGH, false, FindingAction.INSERT,
                        List.of("所有权"),
                        "是否写明付清前所有权仍归卖方。",
                        "价款付清前，货物所有权仍归出卖人。", null),
                deterministic("delay-damages", Gate.LIABILITY, RiskType.COMMERCIAL, false,
                        Severity.MEDIUM, false, FindingAction.COMMENT,
                        predicate(EntityType.DELAY_DAMAGES_DAILY_PER_10000, PredicateOp.LE, 5), null,
                        "日违约金不超过万分之五。"),
                retrieve("liability-cap", Gate.LIABILITY, RiskType.COMMERCIAL, true,
                        CoverageMode.FULL_SCAN, Severity.HIGH, true, FindingAction.INSERT,
                        List.of("赔偿", "责任"),
                        "是否把卖方累计赔偿限制在已付价款以内。",
                        "出卖人累计赔偿不超过已付价款。", null),
                legal("wilful-carveout",
                        "限责或免责条款写明故意和重大过失不予免责，算已达到；这类条款没有该排除，算偏离；条款不是限责或免责，算不是本条。",
                        "故意或重大过失造成的损失不予免责。"),
                retrieve("termination-cure", Gate.EXIT, RiskType.COMMERCIAL, true,
                        CoverageMode.RETRIEVAL, Severity.HIGH, false, FindingAction.INSERT,
                        List.of("解除", "催告"),
                        "对方解除前是否给书面补救期。",
                        "守约方解除前应书面催告，并给予十五日补救期。", null),
                deterministic("dispute-forum", Gate.DISPUTE, RiskType.TEXTUAL, true,
                        Severity.MEDIUM, false, FindingAction.COMMENT,
                        predicate(EntityType.DISPUTE_FORUM, PredicateOp.PRESENT, null), null,
                        "应写明法院或仲裁机构。"),
                deterministic("amount-words", Gate.TEXT, RiskType.TEXTUAL, false,
                        Severity.LOW, false, FindingAction.COMMENT,
                        predicate(EntityType.AMOUNT_IN_FIGURES, PredicateOp.PRESENT, null), null,
                        "大小写金额应一致。"));
    }

    static List<CheckReferenceDto> checks() {
        return rules().stream().map(rule -> {
            CheckReferenceDto reference = new CheckReferenceDto();
            reference.setCheckCode(rule.getCheckCode());
            return reference;
        }).toList();
    }

    private static CheckDefinitionDto legal(String code, String question, String preferred) {
        CheckDefinitionDto check = retrieve(code, Gate.LIABILITY, RiskType.LEGAL_COMPLIANCE, false,
                CoverageMode.FULL_SCAN, Severity.HIGH, true, FindingAction.COMMENT,
                List.of("免责", "故意"), question, preferred, null);
        PlaybookLegalBasisRefDto ref = new PlaybookLegalBasisRefDto();
        ref.setDocumentName("中华人民共和国民法典");
        ref.setArticleNumber("506");
        ref.setBasisType(BasisType.DIRECT);
        check.setLegalBasisRefs(List.of(ref));
        ApplicabilitySpecDto spec = new ApplicabilitySpecDto();
        spec.setApplicableSubjects(List.of("合同当事人"));
        spec.setApplicableScenarios(List.of("免责条款"));
        spec.setRequiredFacts(List.of("条款是否排除故意和重大过失"));
        spec.setConstitutiveConditions(List.of("免责条款未排除故意或重大过失"));
        spec.setExceptions(List.of("条款已写明故意和重大过失不予免责"));
        spec.setLegalConsequences(List.of("该免责约定无效"));
        spec.setLiabilityBasis("民法典第五百零六条");
        check.setApplicabilitySpec(spec);
        return check;
    }

    private static CheckDefinitionDto deterministic(String code, Gate gate, RiskType risk, boolean required,
                                                    Severity severity, boolean redLine, FindingAction action,
                                                    DeterministicPredicateDto<Integer> predicate, String fallback,
                                                    String preferred) {
        CheckDefinitionDto check = base(code, gate, Matcher.DETERMINISTIC, CoverageMode.FULL_SCAN, risk,
                required, severity, redLine, action, preferred, fallback);
        check.setPredicate(predicate);
        return check;
    }

    private static CheckDefinitionDto retrieve(String code, Gate gate, RiskType risk, boolean required,
                                               CoverageMode coverage, Severity severity, boolean redLine,
                                               FindingAction action, List<String> hints, String question,
                                               String preferred, String fallback) {
        CheckDefinitionDto check = base(code, gate, Matcher.RETRIEVE_THEN_VERIFY, coverage, risk,
                required, severity, redLine, action, preferred, fallback);
        check.setHints(hints);
        check.setVerifyQuestion(question);
        return check;
    }

    private static CheckDefinitionDto base(String code, Gate gate, Matcher matcher, CoverageMode coverage,
                                           RiskType risk, boolean required, Severity severity, boolean redLine,
                                           FindingAction action, String preferred, String fallback) {
        CheckDefinitionDto check = new CheckDefinitionDto();
        check.setCheckCode(code);
        check.setGate(gate);
        check.setMatcher(matcher);
        check.setCoverageMode(coverage);
        check.setRiskType(risk);
        check.setRequired(required);
        check.setSeverity(severity);
        check.setRedLine(redLine);
        check.setAction(action);
        check.setPreferredText(preferred);
        check.setFallbackText(fallback);
        return check;
    }

    private static DeterministicPredicateDto<Integer> predicate(EntityType entity, PredicateOp op, Integer value) {
        DeterministicPredicateDto<Integer> predicate = new DeterministicPredicateDto<>();
        predicate.setEntity(entity);
        predicate.setOp(op);
        predicate.setValue(value);
        return predicate;
    }
}
