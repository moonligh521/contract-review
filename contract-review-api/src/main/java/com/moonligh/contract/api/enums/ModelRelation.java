package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ModelRelation 数字枚举。
 */
public enum ModelRelation implements CodeEnum {
    /** 符合 */
    MEETS(1, "符合"),
    /** 违反 */
    VIOLATES(2, "违反"),
    /** 非本检查条款 */
    NOT_THIS_CLAUSE(3, "非本检查条款");

    private final int code;
    private final String description;

    ModelRelation(int code, String description) {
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
    public static ModelRelation fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ModelRelation code 不能为空");
        }
        for (ModelRelation value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ModelRelation code: " + code);
    }

}
