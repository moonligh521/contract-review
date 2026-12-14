package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Stance 数字枚举。
 */
public enum Stance implements CodeEnum {
    /** 代表甲方 */
    PARTY_A(1, "代表甲方"),
    /** 代表乙方 */
    PARTY_B(2, "代表乙方"),
    /** 中立 */
    NEUTRAL(3, "中立");

    private final int code;
    private final String description;

    Stance(int code, String description) {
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
    public static Stance fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("Stance code 不能为空");
        }
        for (Stance value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 Stance code: " + code);
    }

}
