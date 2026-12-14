package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ReviewStage;

@Getter
@Setter
public class ReviewFailure {
    private String internalReasonCode;
    private String message;
    private ReviewStage failedStage;
}
