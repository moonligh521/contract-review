package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ParamType 数字枚举。
 */
public enum ParamType implements CodeEnum {
    /** 字符串 */
    STRING(1, "字符串"),
    /** 整数 */
    INTEGER(2, "整数"),
    /** 小数 */
    DECIMAL(3, "小数"),
    /** 布尔 */
    BOOLEAN(4, "布尔"),
    /** 字符串列表 */
    STRING_LIST(5, "字符串列表");

    private final int code;
    private final String description;

    ParamType(int code, String description) {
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
    public static ParamType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ParamType code 不能为空");
        }
        for (ParamType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ParamType code: " + code);
    }

}
