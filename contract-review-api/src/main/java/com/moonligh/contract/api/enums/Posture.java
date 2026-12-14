package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Posture 数字枚举。
 */
public enum Posture implements CodeEnum {
    /** 克制 */
    RESTRAINED(1, "克制"),
    /** 常规 */
    STANDARD(2, "常规"),
    /** 强势 */
    FIRM(3, "强势");

    private final int code;
    private final String description;

    Posture(int code, String description) {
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
    public static Posture fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("Posture code 不能为空");
        }
        for (Posture value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 Posture code: " + code);
    }

}
