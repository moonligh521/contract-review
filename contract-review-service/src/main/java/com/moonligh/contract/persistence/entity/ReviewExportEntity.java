package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ExportType;
import java.time.LocalDateTime;

/**
 * 导出表实体，对应 `review_export`。
 */
@Getter
@Setter
public class ReviewExportEntity {

    /** 主键 */
    private Long id;
    /** 审查ID */
    private Long reviewId;
    /** 导出类型 */
    private ExportType exportType;
    /** 内容哈希 */
    private String contentSha256;
    /** JSON正文 */
    private String contentJson;
    /** 文本正文 */
    private String contentText;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
