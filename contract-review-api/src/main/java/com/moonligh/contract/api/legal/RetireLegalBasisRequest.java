package com.moonligh.contract.api.legal;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class RetireLegalBasisRequest {
    private Long snapshotId;
    private String reason;
}
