package com.moonligh.contract.api.revision;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ReviewStage;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class RevisionListResponse {
    private Long reviewId;
    private ReviewStage stage;
    private String reviewPackageSha256;
    private List<RevisionItem> items = new ArrayList<>();
}
