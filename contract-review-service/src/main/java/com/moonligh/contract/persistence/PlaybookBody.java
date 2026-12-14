package com.moonligh.contract.persistence;

import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.playbook.CheckReferenceDto;

import java.util.ArrayList;
import java.util.List;

/**
 * 规则包不可变正文，写入 `playbook.body_json`。
 */
public class PlaybookBody {

    private String disclaimer;
    private List<CheckDefinitionDto> rules = new ArrayList<>();
    private List<CheckReferenceDto> checks = new ArrayList<>();

    public String getDisclaimer() {
        return disclaimer;
    }

    public void setDisclaimer(String disclaimer) {
        this.disclaimer = disclaimer;
    }

    public List<CheckDefinitionDto> getRules() {
        return rules;
    }

    public void setRules(List<CheckDefinitionDto> rules) {
        this.rules = rules;
    }

    public List<CheckReferenceDto> getChecks() {
        return checks;
    }

    public void setChecks(List<CheckReferenceDto> checks) {
        this.checks = checks;
    }
}
