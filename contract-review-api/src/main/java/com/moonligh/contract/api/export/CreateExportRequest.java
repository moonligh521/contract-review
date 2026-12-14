package com.moonligh.contract.api.export;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ExportType;
import jakarta.validation.constraints.NotNull;

@Getter
@Setter
public class CreateExportRequest {
    @NotNull
    private Long reviewId;
    @NotNull
    private ExportType type;
}
