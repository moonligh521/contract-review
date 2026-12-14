package com.moonligh.contract.api.review;

import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 创建审查请求。
 */
@Getter
@Setter
public class CreateReviewRequest {

    /** 事项主键 */
    @NotNull
    private Long matterId;

    /** 文档主键 */
    @NotNull
    private Long documentId;

    /** 规则包业务编码 */
    @NotBlank
    private String playbookCode;

    /** 规则包版本 */
    @NotNull
    @Min(1)
    private Integer playbookVersion;
}
