package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * CoverageMode 数字枚举。
 */
public enum CoverageMode implements CodeEnum {
    /** 全文覆盖 */
    FULL_SCAN(1, "全文覆盖"),
    /** 检索覆盖 */
    RETRIEVAL(2, "检索覆盖");

    private final int code;
    private final String description;

    CoverageMode(int code, String description) {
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
    public static CoverageMode fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("CoverageMode code 不能为空");
        }
        for (CoverageMode value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 CoverageMode code: " + code);
    }

}
