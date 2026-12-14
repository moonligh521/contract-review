package com.moonligh.contract.api.legal;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

@Getter
@Setter
public class CreateLegalBasisSnapshotRequest {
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
    private Long supersedesSnapshotId;
}
