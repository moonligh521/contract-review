package com.moonligh.contract.api.revision;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.InsertionAnchorType;
import com.moonligh.contract.api.enums.RevisionTargetType;

@Getter
@Setter
public class RevisionTargetDto {
    private RevisionTargetType type;
    private InsertionAnchorType anchorType;
    private Long clauseId;
    private Integer charStart;
    private Integer charEnd;
    private Integer charOffset;
    private String originalText;
}
