package com.moonligh.contract.api.review;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.FindingKind;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.Severity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class FindingItem {
    private Long findingId;
    private FindingKind findingKind;
    private String checkCode;
    private RiskType riskType;
    private CheckStatus status;
    private Severity severity;
    private boolean redLine;
    private FindingAction action;
    private LocalDate factDate;
    private List<FindingLegalBasisItem> legalBases = new ArrayList<>();
    private Long clauseId;
    private String clauseCode;
    private EvidenceDto evidence;
    /** 可分别定位的证据。跨文档冲突时每侧一条，第一条与 evidence 相同。 */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<EvidenceDto> evidences = new ArrayList<>();
    private Long absenceCoverageCheckExecutionId;
}
