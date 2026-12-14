package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * RevisionTargetType 数字枚举。
 */
public enum RevisionTargetType implements CodeEnum {
    /** 原文区间 */
    RANGE(1, "原文区间"),
    /** 插入点 */
    INSERTION_POINT(2, "插入点"),
    /** 整文档 */
    DOCUMENT(3, "整文档");

    private final int code;
    private final String description;

    RevisionTargetType(int code, String description) {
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
    public static RevisionTargetType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("RevisionTargetType code 不能为空");
        }
        for (RevisionTargetType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 RevisionTargetType code: " + code);
    }

}
