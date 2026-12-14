package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * RiskType 数字枚举。
 */
public enum RiskType implements CodeEnum {
    /** 法律合规 */
    LEGAL_COMPLIANCE(1, "法律合规"),
    /** 内部政策 */
    INTERNAL_POLICY(2, "内部政策"),
    /** 商务 */
    COMMERCIAL(3, "商务"),
    /** 履行 */
    PERFORMANCE(4, "履行"),
    /** 文本 */
    TEXTUAL(5, "文本");

    private final int code;
    private final String description;

    RiskType(int code, String description) {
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
    public static RiskType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("RiskType code 不能为空");
        }
        for (RiskType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 RiskType code: " + code);
    }

}
