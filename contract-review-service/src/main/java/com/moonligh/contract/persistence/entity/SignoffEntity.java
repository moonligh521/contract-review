package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.SignOffDecision;
import com.moonligh.contract.api.enums.SignOffOutcome;
import java.time.LocalDateTime;

/**
 * 签核表实体，对应 `signoff`。
 */
@Getter
@Setter
public class SignoffEntity {

    /** 主键 */
    private Long id;
    /** 审查ID */
    private Long reviewId;
    /** 签核人 */
    private String reviewerId;
    /** 决定 */
    private SignOffDecision decision;
    /** 结果 */
    private SignOffOutcome outcome;
    /** 意见 */
    private String comment;
    /** 审查包哈希 */
    private String reviewPackageSha256;
    /** 确认红线 */
    private Boolean acknowledgeRedLines;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
