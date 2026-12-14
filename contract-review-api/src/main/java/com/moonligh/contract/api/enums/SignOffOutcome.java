package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * SignOffOutcome 数字枚举。
 */
public enum SignOffOutcome implements CodeEnum {
    /** 已批准 */
    APPROVED(1, "已批准"),
    /** 已批准并确认红线 */
    APPROVED_WITH_ACKNOWLEDGED_RED_LINES(2, "已批准并确认红线"),
    /** 已退回 */
    RETURNED(3, "已退回");

    private final int code;
    private final String description;

    SignOffOutcome(int code, String description) {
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
    public static SignOffOutcome fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("SignOffOutcome code 不能为空");
        }
        for (SignOffOutcome value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 SignOffOutcome code: " + code);
    }

}
