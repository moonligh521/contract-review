package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
@Getter
@Setter
public class ExecutionSnapshotDto {
    private String applicationBuild;
    private String ruleExecutorVersion;
    private String docxParserVersion;
    private String segmenterVersion;
    private String outputSchemaVersion;
    private String modelId;
}
