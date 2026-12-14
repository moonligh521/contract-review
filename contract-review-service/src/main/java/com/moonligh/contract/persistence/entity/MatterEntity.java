package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 事项表实体，对应 `matter`。
 */
@Getter
@Setter
public class MatterEntity {

    /** 主键 */
    private Long id;
    /** 租户 */
    private String tenantId;
    /** 标题 */
    private String title;
    /** 合同类型 */
    private ContractType contractType;
    /** 立场 */
    private Stance stance;
    /** 口径 */
    private Posture posture;
    /** 法律适用基准日 */
    private LocalDate legalAsOfDate;
    /** 创建人 */
    private String createdBy;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
