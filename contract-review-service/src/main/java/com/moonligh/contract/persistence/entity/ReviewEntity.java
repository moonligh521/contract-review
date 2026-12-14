package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ReviewStage;
import java.time.LocalDateTime;

/**
 * 审查表实体，对应 `review`。
 */
@Getter
@Setter
public class ReviewEntity {

    /** 主键 */
    private Long id;
    /** 事项ID */
    private Long matterId;
    /** 文档ID */
    private Long documentId;
    /** 规则包ID */
    private Long playbookId;
    /** 规则包编码快照 */
    private String playbookCode;
    /** 规则包版本快照 */
    private Integer playbookVersion;
    /** 阶段 */
    private ReviewStage stage;
    /** 切分器版本 */
    private String segmenterVersion;
    /** 模型标识 */
    private String modelId;
    /** 失败码 */
    private String failureCode;
    /** 失败说明 */
    private String failureMessage;
    /** 失败阶段 */
    private ReviewStage failedStage;
    /** 审查包哈希 */
    private String reviewPackageSha256;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
