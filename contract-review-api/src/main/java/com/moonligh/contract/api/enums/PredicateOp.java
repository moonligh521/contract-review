package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * PredicateOp 数字枚举。
 */
public enum PredicateOp implements CodeEnum {
    /** 等于 */
    EQ(1, "等于"),
    /** 不等于 */
    NE(2, "不等于"),
    /** 小于 */
    LT(3, "小于"),
    /** 小于等于 */
    LE(4, "小于等于"),
    /** 大于 */
    GT(5, "大于"),
    /** 大于等于 */
    GE(6, "大于等于"),
    /** 存在 */
    PRESENT(7, "存在"),
    /** 不存在 */
    ABSENT(8, "不存在");

    private final int code;
    private final String description;

    PredicateOp(int code, String description) {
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
    public static PredicateOp fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("PredicateOp code 不能为空");
        }
        for (PredicateOp value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 PredicateOp code: " + code);
    }

}
