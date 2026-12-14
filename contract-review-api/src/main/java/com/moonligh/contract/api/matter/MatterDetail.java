package com.moonligh.contract.api.matter;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 事项详情。
 */
@Getter
@Setter
public class MatterDetail {

    /** 事项主键 */
    private Long matterId;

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

    /** 创建时间 */
    private Instant createdAt;

    /** 创建账号 */
    private String createdBy;

    /** 关联文档数量 */
    private Integer documentCount;

    /** 关联审查数量 */
    private Integer reviewCount;
}
