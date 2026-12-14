package com.moonligh.contract.api.legal;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class PublishLegalBasisRequest {
    private Long snapshotId;
    private String expectedContentSha256;
}
