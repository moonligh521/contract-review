package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.ExclusionReason;
import java.time.LocalDateTime;

/**
 * 来源锚点表实体，对应 `source_anchor`。
 */
@Getter
@Setter
public class SourceAnchorEntity {

    /** 主键 */
    private Long id;
    /** 文档ID */
    private Long documentId;
    /** 来源单元业务码 */
    private String sourceUnitCode;
    /** 文档部件 */
    private DocumentPart documentPart;
    /** run起点 */
    private Integer runStart;
    /** run终点 */
    private Integer runEnd;
    /** 来源文本 */
    private String sourceText;
    /** 规范起点 */
    private Integer canonicalStart;
    /** 规范终点 */
    private Integer canonicalEnd;
    /** 是否纳入审查 */
    private Boolean includedInReview;
    /** 排除原因 */
    private ExclusionReason exclusionReason;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
