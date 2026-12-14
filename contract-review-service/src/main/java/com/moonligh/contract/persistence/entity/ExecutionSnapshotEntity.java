package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

/**
 * 执行依赖快照表实体，对应 `execution_snapshot`。
 */
@Getter
@Setter
public class ExecutionSnapshotEntity {

    /** 主键 */
    private Long id;
    /** 审查ID */
    private Long reviewId;
    /** 规则包哈希 */
    private String playbookContentSha256;
    /** 检查定义哈希 */
    private String checkDefinitionSha256;
    /** 规则引擎版本 */
    private String ruleEngineVersion;
    /** 应用版本 */
    private String appBuildVersion;
    /** Git commit */
    private String gitCommit;
    /** 解析器版本 */
    private String parserVersion;
    /** 切分器版本 */
    private String segmenterVersion;
    /** 输出Schema版本 */
    private String outputSchemaVersion;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
