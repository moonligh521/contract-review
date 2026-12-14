package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ClauseExecutionStatus 数字枚举。
 */
public enum ClauseExecutionStatus implements CodeEnum {
    /** 待执行 */
    PENDING(1, "待执行"),
    /** 已检查 */
    CHECKED(2, "已检查"),
    /** 已过滤 */
    FILTERED(3, "已过滤"),
    /** 执行失败 */
    FAILED(4, "执行失败");

    private final int code;
    private final String description;

    ClauseExecutionStatus(int code, String description) {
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
    public static ClauseExecutionStatus fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ClauseExecutionStatus code 不能为空");
        }
        for (ClauseExecutionStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ClauseExecutionStatus code: " + code);
    }

}
