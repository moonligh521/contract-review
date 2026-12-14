package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * EntitySource 数字枚举。
 */
public enum EntitySource implements CodeEnum {
    /** 规则抽取 */
    RULE(1, "规则抽取"),
    /** 模型抽取 */
    MODEL(2, "模型抽取"),
    /** 律师校正 */
    LAWYER(3, "律师校正");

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
        if (code == null) {
            throw new IllegalArgumentException("EntitySource code 不能为空");
        }
        for (EntitySource value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 EntitySource code: " + code);
    }

}
