package com.moonligh.contract.api.document;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class SafeError {
    private String internalReasonCode;
    private String message;
}
