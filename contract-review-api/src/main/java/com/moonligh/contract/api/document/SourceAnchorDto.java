package com.moonligh.contract.api.document;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.ExclusionReason;

@Getter
@Setter
public class SourceAnchorDto {
    private Long anchorId;
    private DocumentPart documentPart;
    private String sourceUnitCode;
    private Integer runStart;
    private Integer runEnd;
    private String sourceText;
    private Integer canonicalStart;
    private Integer canonicalEnd;
    private boolean includedInReview;
    private ExclusionReason exclusionReason;
}
