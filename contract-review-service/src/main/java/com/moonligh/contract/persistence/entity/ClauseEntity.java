package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

/**
 * 条款表实体，对应 `clause`。
 */
@Getter
@Setter
public class ClauseEntity {

    /** 主键 */
    private Long id;
    /** 文档ID */
    private Long documentId;
    /** 条款业务码 */
    private String clauseCode;
    /** 标题 */
    private String heading;
    /** 起点 */
    private Integer charStart;
    /** 终点 */
    private Integer charEnd;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
