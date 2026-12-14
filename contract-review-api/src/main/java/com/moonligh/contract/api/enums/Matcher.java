package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matcher 数字枚举。
 */
public enum Matcher implements CodeEnum {
    /** 确定性 */
    DETERMINISTIC(1, "确定性"),
    /** 检索后核验 */
    RETRIEVE_THEN_VERIFY(2, "检索后核验");

    private final int code;
    private final String description;

    Matcher(int code, String description) {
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
    public static Matcher fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("Matcher code 不能为空");
        }
        for (Matcher value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 Matcher code: " + code);
    }

}
