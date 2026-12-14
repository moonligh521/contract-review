package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class ApplicabilitySpecDto {
    private List<String> applicableSubjects = new ArrayList<>();
    private List<String> applicableScenarios = new ArrayList<>();
    private List<String> requiredFacts = new ArrayList<>();
    private List<String> constitutiveConditions = new ArrayList<>();
    private List<String> exceptions = new ArrayList<>();
    private List<String> legalConsequences = new ArrayList<>();
    private String liabilityBasis;
}
