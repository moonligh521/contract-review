package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ReviewStage;

import java.time.Instant;

@Getter
@Setter
public class ReviewAccepted {
    private Long reviewId;
    private ReviewStage stage;
    private boolean complete;
    private Long retryAfterMs;
    private Instant createdAt;
}
