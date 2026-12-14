package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * SignOffDecision 数字枚举。
 */
public enum SignOffDecision implements CodeEnum {
    /** 批准 */
    APPROVE(1, "批准"),
    /** 退回 */
    RETURN(2, "退回");

    private final int code;
    private final String description;

    SignOffDecision(int code, String description) {
        this.code = code;
        this.description = description;
    }

    @JsonValue
    @Override
    public int getCode() {
        return code;
    }

    @Override
    public String getDescription() {
        return description;
    }

    /**
     * 按数字编码解析枚举。
     *
     * @param code 数字编码
     * @return 枚举值
     */
    @JsonCreator
    public static SignOffDecision fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("SignOffDecision code 不能为空");
        }
        for (SignOffDecision value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 SignOffDecision code: " + code);
    }

}
