package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.LegalBasisReviewDecision;
import java.time.LocalDateTime;

/**
 * 法条复核记录表实体，对应 `legal_basis_review_record`。
 */
@Getter
@Setter
public class LegalBasisReviewRecordEntity {

    /** 主键 */
    private Long id;
    /** 快照ID */
    private Long snapshotId;
    /** 决定 */
    private LegalBasisReviewDecision decision;
    /** 意见 */
    private String comment;
    /** 复核人 */
    private String reviewerId;
    /** 期望哈希 */
    private String expectedContentSha256;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
