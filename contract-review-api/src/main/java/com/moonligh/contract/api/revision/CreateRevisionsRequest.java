package com.moonligh.contract.api.revision;

import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class CreateRevisionsRequest {
    @NotNull
    private Long reviewId;
    private List<Long> findingIds = new ArrayList<>();
}
