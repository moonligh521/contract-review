package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ClauseExecutionStatus;
import com.moonligh.contract.api.enums.ModelRelation;
import java.time.LocalDateTime;

/**
 * 逐条款覆盖表实体，对应 `check_coverage`。
 */
@Getter
@Setter
public class CheckCoverageEntity {

    /** 主键 */
    private Long id;
    /** 检查执行ID */
    private Long checkExecutionId;
    /** 条款ID */
    private Long clauseId;
    /** 执行状态 */
    private ClauseExecutionStatus executionStatus;
    /** 模型关系 */
    private ModelRelation modelRelation;
    /** 过滤器编码 */
    private String filterCode;
    /** 过滤器版本 */
    private Integer filterVersion;
    /** 过滤原因 */
    private String filterReason;
    /** 错误码 */
    private String errorCode;
    /** 检查编码（联表） */
    private String checkCode;
    /** 条款业务码（联表） */
    private String clauseCode;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
