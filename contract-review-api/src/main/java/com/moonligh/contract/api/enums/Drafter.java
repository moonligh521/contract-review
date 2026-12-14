package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Drafter 数字枚举。
 */
public enum Drafter implements CodeEnum {
    /** 模板 */
    TEMPLATE(1, "模板"),
    /** 模型 */
    MODEL(2, "模型"),
    /** 律师 */
    LAWYER(3, "律师");

    private final int code;
    private final String description;

    Drafter(int code, String description) {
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
    public static Drafter fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("Drafter code 不能为空");
        }
        for (Drafter value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 Drafter code: " + code);
    }

}
