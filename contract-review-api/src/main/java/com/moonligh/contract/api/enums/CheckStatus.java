package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * CheckStatus 数字枚举。
 */
public enum CheckStatus implements CodeEnum {
    /** 通过 */
    PASS(1, "通过"),
    /** 有风险 */
    RISK(2, "有风险"),
    /** 缺失 */
    NOT_FOUND(3, "缺失"),
    /** 证据不足 */
    INSUFFICIENT_EVIDENCE(4, "证据不足");

    private final int code;
    private final String description;

    CheckStatus(int code, String description) {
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
    public static CheckStatus fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("CheckStatus code 不能为空");
        }
        for (CheckStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 CheckStatus code: " + code);
    }

}
