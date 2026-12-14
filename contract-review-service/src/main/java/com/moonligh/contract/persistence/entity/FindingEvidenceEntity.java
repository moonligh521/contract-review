package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

/**
 * 发现证据表实体，对应 `finding_evidence`。
 */
@Getter
@Setter
public class FindingEvidenceEntity {

    /** 主键 */
    private Long id;
    /** 发现ID */
    private Long findingId;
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
