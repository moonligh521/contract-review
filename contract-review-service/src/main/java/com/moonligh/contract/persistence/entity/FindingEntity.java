package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.FindingKind;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.Severity;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 发现表实体，对应 `finding`。
 */
@Getter
@Setter
public class FindingEntity {

    /** 主键 */
    private Long id;
    /** 审查ID */
    private Long reviewId;
    /** 检查执行ID */
    private Long checkExecutionId;
    /** 检查编码 */
    private String checkCode;
    /** 发现类型 */
    private FindingKind findingKind;
    /** 风险性质 */
    private RiskType riskType;
    /** 状态 */
    private CheckStatus status;
    /** 等级 */
    private Severity severity;
    /** 是否红线 */
    private Boolean redLine;
    /** 动作 */
    private FindingAction action;
    /** 事实日期 */
    private LocalDate factDate;
    /** 条款ID */
    private Long clauseId;
    /** 条款业务码（联表） */
    private String clauseCode;
    /** 缺失覆盖执行ID */
    private Long absenceCoverageCheckExecutionId;
    /** 摘要 */
    private String summary;
    /** 去重键 */
    private String dedupKey;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
