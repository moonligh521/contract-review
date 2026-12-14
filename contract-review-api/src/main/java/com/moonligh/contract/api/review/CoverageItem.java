package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ClauseExecutionStatus;
import com.moonligh.contract.api.enums.ModelRelation;

@Getter
@Setter
public class CoverageItem {
    private Long checkExecutionId;
    private String checkCode;
    private Long clauseId;
    private String clauseCode;
    private ClauseExecutionStatus executionStatus;
    private ModelRelation modelRelation;
    private EvidenceDto evidence;
    private CoverageFilter filter;
    private Integer errorCode;
}
