package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.enums.TemporalApplicability;
import com.moonligh.contract.api.enums.ValidityStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 法条快照表实体，对应 `legal_basis_snapshot`。
 */
@Getter
@Setter
public class LegalBasisSnapshotEntity {

    /** 主键 */
    private Long id;
    /** 法规名称 */
    private String lawName;
    /** 制定机关 */
    private String issuingAuthority;
    /** 条款项 */
    private String articleRef;
    /** 法条原文 */
    private String articleText;
    /** 公布日期 */
    private LocalDate publishDate;
    /** 施行日期 */
    private LocalDate effectiveDate;
    /** 失效日期 */
    private LocalDate repealDate;
    /** 来源URL */
    private String sourceUrl;
    /** 版本号 */
    private String versionLabel;
    /** 来源核验 */
    private SourceVerification sourceVerification;
    /** 效力状态 */
    private ValidityStatus validityStatus;
    /** 时间适用 */
    private TemporalApplicability temporalApplicability;
    /** 治理状态 */
    private LegalBasisSnapshotStatus governanceStatus;
    /** 内容哈希 */
    private String contentSha256;
    /** 接口扩展 JSON */
    private String extraJson;
    /** 被替代快照 */
    private Long supersedesSnapshotId;
    /** 创建人 */
    private String createdBy;
    /** 复核人 */
    private String reviewedBy;
    /** 发布人 */
    private String publishedBy;
    /** 复核时间 */
    private LocalDateTime reviewedAt;
    /** 发布时间 */
    private LocalDateTime publishedAt;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
