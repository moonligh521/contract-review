package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class EvidenceDto {
    private Integer charStart;
    private Integer charEnd;
    private String quote;
    private List<Long> sourceAnchorIds = new ArrayList<>();
}
