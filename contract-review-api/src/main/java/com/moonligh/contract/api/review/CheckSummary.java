package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.CoverageStatus;
import com.moonligh.contract.api.enums.Severity;

@Getter
@Setter
public class CheckSummary {
    private Long checkExecutionId;
    private String checkCode;
    private CheckStatus status;
    private CoverageStatus coverageStatus;
    private boolean required;
    private boolean redLine;
    private Severity severity;
    private Integer expectedClauseCount;
    private Integer completedClauseCount;
    private Integer failedClauseCount;
    private Integer findingCount;
    private String checkDefinitionSha256;
}
