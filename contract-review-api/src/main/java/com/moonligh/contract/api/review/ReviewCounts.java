package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class ReviewCounts {
    private Integer checks;
    private Integer risks;
    private Integer redLines;
    private Integer insufficientEvidence;
}
