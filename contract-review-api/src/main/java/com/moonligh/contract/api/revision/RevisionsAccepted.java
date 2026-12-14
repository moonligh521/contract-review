package com.moonligh.contract.api.revision;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ReviewStage;

@Getter
@Setter
public class RevisionsAccepted {
    private Long reviewId;
    private ReviewStage stage;
    private Integer revisionStatus;
    private Long retryAfterMs;
}
