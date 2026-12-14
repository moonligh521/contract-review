package com.moonligh.contract.api.document;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.ExclusionReason;

@Getter
@Setter
public class ExcludedPart {
    private DocumentPart documentPart;
    private String sourceUnitCode;
    private ExclusionReason reason;
}
