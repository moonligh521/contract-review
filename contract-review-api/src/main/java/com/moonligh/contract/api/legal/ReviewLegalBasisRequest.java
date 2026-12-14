package com.moonligh.contract.api.legal;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.LegalBasisReviewDecision;

@Getter
@Setter
public class ReviewLegalBasisRequest {
    private Long snapshotId;
    private LegalBasisReviewDecision decision;
    private String comment;
    private String expectedContentSha256;
}
