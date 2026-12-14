package com.moonligh.contract.api.review;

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
    private Long absenceCoverageCheckExecutionId;
}
