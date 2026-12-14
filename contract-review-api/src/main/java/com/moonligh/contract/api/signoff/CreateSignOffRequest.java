package com.moonligh.contract.api.signoff;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.SignOffDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Getter
@Setter
public class CreateSignOffRequest {
    @NotNull
    private Long reviewId;
    @NotNull
    private SignOffDecision decision;
    private String comment;
    @NotBlank
    @Pattern(regexp = "[0-9a-f]{64}")
    private String reviewPackageSha256;
    private boolean acknowledgeRedLines;
}
