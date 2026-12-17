package com.moonligh.contract.api.audit;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 一次审计查询留痕。不含合同正文。 */
@Getter
@Setter
public class AuditReadItem {
    /** 账号 */
    private String accountId;
    /** 路径 */
    private String path;
    /** 查询时间 */
    private Instant queriedAt;
}
