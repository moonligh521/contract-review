package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.CoverageStatus;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.Gate;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.Severity;
import java.time.LocalDateTime;

/**
 * 检查执行表实体，对应 `check_execution`。
 */
@Getter
@Setter
public class CheckExecutionEntity {

    /** 主键 */
    private Long id;
    /** 审查ID */
    private Long reviewId;
    /** 检查编码 */
    private String checkCode;
    /** 门禁 */
    private Gate gate;
    /** 状态 */
    private CheckStatus status;
    /** 覆盖状态 */
    private CoverageStatus coverageStatus;
    /** 风险性质 */
    private RiskType riskType;
    /** 等级 */
    private Severity severity;
    /** 是否红线 */
    private Boolean redLine;
    /** 动作 */
    private FindingAction action;
    /** 期望条款数 */
    private Integer expectedClauseCount;
    /** 完成条款数 */
    private Integer completedClauseCount;
    /** 失败条款数 */
    private Integer failedClauseCount;
    /** 检查定义哈希 */
    private String checkDefinitionSha256;
    /** 排序 */
    private Integer sortOrder;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
