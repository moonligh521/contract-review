package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ReviewStage;
import java.time.LocalDateTime;

/**
 * 阶段审计表实体，对应 `review_step`。
 */
@Getter
@Setter
public class ReviewStepEntity {

    /** 主键 */
    private Long id;
    /** 审查ID */
    private Long reviewId;
    /** 阶段 */
    private ReviewStage stage;
    /** 输入哈希 */
    private String inputSha256;
    /** 输出哈希 */
    private String outputSha256;
    /** 提示词哈希 */
    private String promptSha256;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
