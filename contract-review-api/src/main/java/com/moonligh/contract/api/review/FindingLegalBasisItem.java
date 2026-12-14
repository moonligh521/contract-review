package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.BasisType;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.enums.TemporalApplicability;
import com.moonligh.contract.api.enums.ValidityStatus;

@Getter
@Setter
public class FindingLegalBasisItem {
    private Long snapshotId;
    private BasisType basisType;
    private String documentName;
    private String articleNumber;
    private String versionNo;
    private SourceVerification sourceVerification;
    private ValidityStatus validityStatus;
    private TemporalApplicability temporalApplicability;
    private String originalText;
    private String contentSha256;
    private String applicabilityExplanation;
}
