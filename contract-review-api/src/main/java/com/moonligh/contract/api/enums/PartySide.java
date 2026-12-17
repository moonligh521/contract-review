package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 单元格上的合同主体是哪一方。
 */
public enum PartySide implements CodeEnum {
    /** 甲方 */
    PARTY_A(1, "甲方"),
    /** 乙方 */
    PARTY_B(2, "乙方");

    private final int code;
    private final String description;

    PartySide(int code, String description) {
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
    public static PartySide fromCode(Integer code) {
        return EnumCodes.require(PartySide.class, code);
    }

}
