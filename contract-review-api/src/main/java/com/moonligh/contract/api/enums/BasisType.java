package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * BasisType 数字枚举。
 */
public enum BasisType implements CodeEnum {
    /** 直接依据 */
    DIRECT(1, "直接依据"),
    /** 责任依据 */
    LIABILITY(2, "责任依据"),
    /** 程序依据 */
    PROCEDURE(3, "程序依据"),
    /** 辅助依据 */
    SUPPORTING(4, "辅助依据");

    private final int code;
    private final String description;

    BasisType(int code, String description) {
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
    public static BasisType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("BasisType code 不能为空");
        }
        for (BasisType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 BasisType code: " + code);
    }

}
