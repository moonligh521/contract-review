package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class PublishPlaybookRequest {
    private String playbookCode;
    private Integer version;
    private String expectedContentSha256;
}
