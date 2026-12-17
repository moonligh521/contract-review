package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 要素单元格的来源。只有解析器和模型。
 */
public enum EntitySource implements CodeEnum {
    /** 解析器 */
    PARSER(1, "解析器"),
    /** 模型 */
    MODEL(2, "模型");

    private final int code;
    private final String description;

    EntitySource(int code, String description) {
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
    public static EntitySource fromCode(Integer code) {
        return EnumCodes.require(EntitySource.class, code);
    }

}
