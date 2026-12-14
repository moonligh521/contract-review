package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ValidityStatus 数字枚举。
 */
public enum ValidityStatus implements CodeEnum {
    /** 现行有效 */
    CURRENT(1, "现行有效"),
    /** 历史版本 */
    HISTORICAL(2, "历史版本"),
    /** 已废止 */
    REPEALED(3, "已废止");

    private final int code;
    private final String description;

    ValidityStatus(int code, String description) {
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
    public static ValidityStatus fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ValidityStatus code 不能为空");
        }
        for (ValidityStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ValidityStatus code: " + code);
    }

}
