package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * CoverageStatus 数字枚举。
 */
public enum CoverageStatus implements CodeEnum {
    /** 覆盖完整 */
    COMPLETE(1, "覆盖完整"),
    /** 覆盖不完整 */
    INCOMPLETE(2, "覆盖不完整");

    private final int code;
    private final String description;

    CoverageStatus(int code, String description) {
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
    public static CoverageStatus fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("CoverageStatus code 不能为空");
        }
        for (CoverageStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 CoverageStatus code: " + code);
    }

}
