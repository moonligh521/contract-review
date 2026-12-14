package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.Drafter;
import com.moonligh.contract.api.enums.InsertionAnchorType;
import com.moonligh.contract.api.enums.RevisionAction;
import com.moonligh.contract.api.enums.RevisionTargetType;
import java.time.LocalDateTime;

/**
 * 修订表实体，对应 `revision`。
 */
@Getter
@Setter
public class RevisionEntity {

    /** 主键 */
    private Long id;
    /** 审查ID */
    private Long reviewId;
    /** 发现ID */
    private Long findingId;
    /** 文档ID */
    private Long documentId;
    /** 文档哈希 */
    private String documentSha256;
    /** 动作 */
    private RevisionAction action;
    /** 目标类型 */
    private RevisionTargetType targetType;
    /** 条款ID */
    private Long clauseId;
    /** 起点 */
    private Integer charStart;
    /** 终点 */
    private Integer charEnd;
    /** 原文 */
    private String originalText;
    /** 插入锚点 */
    private InsertionAnchorType anchorType;
    /** 插入偏移 */
    private Integer charOffset;
    /** 建议文本 */
    private String newText;
    /** 备选文本 */
    private String alternateText;
    /** 起草来源 */
    private Drafter drafter;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
