package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * InsertionAnchorType 数字枚举。
 */
public enum InsertionAnchorType implements CodeEnum {
    /** 某条款之后 */
    CLAUSE_AFTER(1, "某条款之后"),
    /** 文档末尾 */
    DOCUMENT_END(2, "文档末尾");

    private final int code;
    private final String description;

    InsertionAnchorType(int code, String description) {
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
    public static InsertionAnchorType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("InsertionAnchorType code 不能为空");
        }
        for (InsertionAnchorType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 InsertionAnchorType code: " + code);
    }

}
