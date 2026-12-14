package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ReviewJobStatus;
import com.moonligh.contract.api.enums.ReviewStage;
import java.time.LocalDateTime;

/**
 * Outbox任务表实体，对应 `review_job`。
 */
@Getter
@Setter
public class ReviewJobEntity {

    /** 主键 */
    private Long id;
    /** 审查ID */
    private Long reviewId;
    /** 目标阶段 */
    private ReviewStage stage;
    /** 输入哈希 */
    private String inputSha256;
    /** 消息键 */
    private String messageKey;
    /** 状态 */
    private ReviewJobStatus status;
    /** 尝试次数 */
    private Integer attemptCount;
    /** 下次尝试时间 */
    private LocalDateTime nextAttemptAt;
    /** 最后错误 */
    private String lastError;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
