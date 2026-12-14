package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Gate 数字枚举。
 */
public enum Gate implements CodeEnum {
    /** 效力 */
    VALIDITY(1, "效力"),
    /** 主体 */
    SUBJECT(2, "主体"),
    /** 履行 */
    PERFORMANCE(3, "履行"),
    /** 责任 */
    LIABILITY(4, "责任"),
    /** 退出 */
    EXIT(5, "退出"),
    /** 争议 */
    DISPUTE(6, "争议"),
    /** 文本 */
    TEXT(7, "文本");

    private final int code;
    private final String description;

    Gate(int code, String description) {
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
    public static Gate fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("Gate code 不能为空");
        }
        for (Gate value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 Gate code: " + code);
    }

}
