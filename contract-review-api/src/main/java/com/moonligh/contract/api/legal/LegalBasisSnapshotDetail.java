package com.moonligh.contract.api.legal;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.LegalBasisReviewDecision;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.enums.TemporalApplicability;
import com.moonligh.contract.api.enums.ValidityStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class LegalBasisSnapshotDetail {
    private Long snapshotId;
    private String documentName;
    private String issuingAuthority;
    private String articleNumber;
    private String paragraphNumber;
    private String itemNumber;
    private String originalText;
    private LocalDate promulgationDate;
    private LocalDate effectiveDate;
    private LocalDate expiryDate;
    private String sourceUrl;
    private String versionNo;
    private SourceVerification sourceVerification;
    private ValidityStatus validityStatus;
    private TemporalApplicability temporalApplicability;
    private Instant verifiedAt;
    private Long supersedesSnapshotId;
    private LegalBasisSnapshotStatus status;
    private String contentSha256;
    private List<ReviewRecord> reviews = new ArrayList<>();
    private String createdBy;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant publishedAt;
    private Instant retiredAt;
    private String retirementReason;
    @Getter
    @Setter
    public static class ReviewRecord {
        private String reviewerId;
        private LegalBasisReviewDecision decision;
        private String comment;
        private Instant reviewedAt;
    }
}
