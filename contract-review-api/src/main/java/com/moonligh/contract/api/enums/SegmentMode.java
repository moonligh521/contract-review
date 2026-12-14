package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * SegmentMode 数字枚举。
 */
public enum SegmentMode implements CodeEnum {
    /** 按标题切分 */
    HEADING(1, "按标题切分"),
    /** 按段落回退 */
    PARAGRAPH_FALLBACK(2, "按段落回退");

    private final int code;
    private final String description;

    SegmentMode(int code, String description) {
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
    public static SegmentMode fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("SegmentMode code 不能为空");
        }
        for (SegmentMode value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 SegmentMode code: " + code);
    }

}
