package com.moonligh.contract.api.signoff;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.SignOffOutcome;

import java.time.Instant;

@Getter
@Setter
public class SignOffResult {
    private Long signOffId;
    private Long reviewId;
    private SignOffOutcome outcome;
    private String reviewPackageSha256;
    private Instant signedAt;
}
