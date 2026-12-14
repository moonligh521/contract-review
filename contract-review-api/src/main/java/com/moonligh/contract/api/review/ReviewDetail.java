package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ReviewStage;

import java.time.Instant;

/**
 * 审查概要。
 */
@Getter
@Setter
public class ReviewDetail {
    private Long reviewId;
    private Long matterId;
    private Long documentId;
    private ReviewStage stage;
    private boolean complete;
    private boolean redLineOpen;
    private PlaybookReference playbook;
    private ExecutionSnapshotDto executionSnapshot;
    private ReviewCounts counts;
    private String reviewPackageSha256;
    private Long retryAfterMs;
    private ReviewFailure failure;
    private Instant createdAt;
    private Instant updatedAt;
}
