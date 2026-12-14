package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ParseStatus 数字枚举。
 */
public enum ParseStatus implements CodeEnum {
    /** 等待解析 */
    PENDING(1, "等待解析"),
    /** 解析中 */
    PARSING(2, "解析中"),
    /** 可审查 */
    READY(3, "可审查"),
    /** 解析失败 */
    FAILED(4, "解析失败"),
    /** 结构不支持 */
    UNSUPPORTED_STRUCTURE(5, "结构不支持");

    private final int code;
    private final String description;

    ParseStatus(int code, String description) {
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
    public static ParseStatus fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ParseStatus code 不能为空");
        }
        for (ParseStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ParseStatus code: " + code);
    }

}
