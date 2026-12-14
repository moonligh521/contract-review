package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.CoverageMode;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.Gate;
import com.moonligh.contract.api.enums.Matcher;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.Severity;

import java.util.ArrayList;
import java.util.List;

/**
 * 检查定义。
 */
@Getter
@Setter
public class CheckDefinitionDto {

    /** 检查业务编码 */
    private String checkCode;

    /** 门禁 */
    private Gate gate;

    /** 匹配方式 */
    private Matcher matcher;

    /** 覆盖模式 */
    private CoverageMode coverageMode;

    /** 风险性质 */
    private RiskType riskType;

    /** 是否必检 */
    private boolean required;

    /** 等级 */
    private Severity severity;

    /** 是否红线 */
    private boolean redLine;

    /** 动作 */
    private FindingAction action;

    /** 参数声明 */
    private List<CheckParameterDefinitionDto<?>> parameterDefinitions = new ArrayList<>();

    private List<String> hints = new ArrayList<>();
    private String verifyQuestion;
    private DeterministicPredicateDto<?> predicate;
    private String preferredText;
    private String fallbackText;
    private List<PlaybookLegalBasisRefDto> legalBasisRefs = new ArrayList<>();
    private ApplicabilitySpecDto applicabilitySpec;
public List<CheckParameterDefinitionDto<?>> getParameterDefinitions() { return parameterDefinitions; }
public DeterministicPredicateDto<?> getPredicate() { return predicate; }
}
