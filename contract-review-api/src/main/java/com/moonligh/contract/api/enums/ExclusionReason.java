package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ExclusionReason 数字枚举。
 */
public enum ExclusionReason implements CodeEnum {
    /** 第一期排除 */
    FIRST_PHASE_EXCLUDED(1, "第一期排除"),
    /** 空内容 */
    EMPTY(2, "空内容"),
    /** 不支持结构 */
    UNSUPPORTED(3, "不支持结构");

    private final int code;
    private final String description;

    ExclusionReason(int code, String description) {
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
    public static ExclusionReason fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ExclusionReason code 不能为空");
        }
        for (ExclusionReason value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ExclusionReason code: " + code);
    }

}
