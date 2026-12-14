package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.BasisType;
import java.time.LocalDateTime;

/**
 * 发现法条关联表实体，对应 `finding_legal_basis`。
 */
@Getter
@Setter
public class FindingLegalBasisEntity {

    /** 主键 */
    private Long id;
    /** 发现ID */
    private Long findingId;
    /** 法条快照ID */
    private Long legalBasisSnapshotId;
    /** 依据类型 */
    private BasisType basisType;
    /** 适用说明 */
    private String applicabilityExplanation;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
