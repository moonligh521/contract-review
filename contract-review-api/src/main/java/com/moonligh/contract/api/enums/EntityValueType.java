package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * EntityValueType 数字枚举。
 */
public enum EntityValueType implements CodeEnum {
    /** 文本值 */
    TEXT(1, "文本值"),
    /** 数值 */
    NUMBER(2, "数值"),
    /** 日期值 */
    DATE(3, "日期值"),
    /** 布尔值 */
    BOOLEAN(4, "布尔值");

    private final int code;
    private final String description;

    EntityValueType(int code, String description) {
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
    public static EntityValueType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("EntityValueType code 不能为空");
        }
        for (EntityValueType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 EntityValueType code: " + code);
    }

}
