package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * LiabilityCapBasis 数字枚举。
 */
public enum LiabilityCapBasis implements CodeEnum {
    /** 合同价款 */
    CONTRACT_PRICE(1, "合同价款"),
    /** 固定金额 */
    FIXED_AMOUNT(2, "固定金额"),
    /** 其他 */
    OTHER(3, "其他");

    private final int code;
    private final String description;

    LiabilityCapBasis(int code, String description) {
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
    public static LiabilityCapBasis fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("LiabilityCapBasis code 不能为空");
        }
        for (LiabilityCapBasis value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 LiabilityCapBasis code: " + code);
    }

}
