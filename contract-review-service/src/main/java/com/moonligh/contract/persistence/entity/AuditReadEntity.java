package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 审计查询留痕，对应 `audit_read`。 */
@Getter
@Setter
public class AuditReadEntity {
    /** 主键 */
    private Long id;
    /** 账号 */
    private String accountId;
    /** 路径 */
    private String path;
    /** 查询时间 */
    private LocalDateTime queriedAt;
}
