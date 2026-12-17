package com.moonligh.contract.api.matter;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * 授予事项读取权限的请求。
 */
@Getter
@Setter
public class GrantMatterRequest {

    /** 事项主键 */
    @NotNull
    private Long matterId;

    /** 被授权账号 */
    @NotBlank
    private String accountId;
}
