package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class ValidatePlaybookRequest {
    private String playbookCode;
    private Integer version;
}
