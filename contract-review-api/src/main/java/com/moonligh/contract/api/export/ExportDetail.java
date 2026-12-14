package com.moonligh.contract.api.export;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ExportType;

import java.time.Instant;

/**
 * 导出详情。content 的实际类型由 ExportType 决定，并由调用方通过泛型固定。
 */
@Getter
@Setter
public class ExportDetail<T> {
    private Long exportId;
    private Long reviewId;
    private ExportType type;
    private String contentSha256;
    private T content;
    private Instant createdAt;
}
