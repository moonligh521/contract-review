package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

/**
 * 覆盖证据表实体，对应 `coverage_evidence`。
 */
@Getter
@Setter
public class CoverageEvidenceEntity {

    /** 主键 */
    private Long id;
    /** 覆盖ID */
    private Long checkCoverageId;
    /** 证据原文 */
    private String quote;
    /** 起点 */
    private Integer charStart;
    /** 终点 */
    private Integer charEnd;
    /** 排序 */
    private Integer sortOrder;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
