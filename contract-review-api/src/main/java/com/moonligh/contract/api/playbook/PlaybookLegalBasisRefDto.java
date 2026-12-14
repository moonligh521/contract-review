package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.BasisType;

@Getter
@Setter
public class PlaybookLegalBasisRefDto {
    private Long snapshotId;
    private String documentName;
    private String articleNumber;
    private String paragraphNumber;
    private String itemNumber;
    private BasisType basisType;
}
