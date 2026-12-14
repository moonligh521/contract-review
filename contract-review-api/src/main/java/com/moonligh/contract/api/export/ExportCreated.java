package com.moonligh.contract.api.export;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ExportType;

import java.time.Instant;

@Getter
@Setter
public class ExportCreated {
    private Long exportId;
    private Long reviewId;
    private ExportType type;
    private String contentSha256;
    private String location;
    private Instant createdAt;
}
