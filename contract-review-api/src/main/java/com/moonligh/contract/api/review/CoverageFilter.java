package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class CoverageFilter {
    private String filterCode;
    private Integer filterVersion;
    private String reason;
    private FilterEvidence evidence;
}
