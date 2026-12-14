package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class IdempotencyRecordEntity {
    private String scopeKey;
    private String requestDigest;
    private String responseJson;
    private Boolean complete;
}
