package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * PlaybookStatus 数字枚举。
 */
public enum PlaybookStatus implements CodeEnum {
    /** 草稿 */
    DRAFT(1, "草稿"),
    /** 已校验 */
    VALIDATED(2, "已校验"),
    /** 已发布 */
    PUBLISHED(3, "已发布");

    private final int code;
    private final String description;

    PlaybookStatus(int code, String description) {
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
    public static PlaybookStatus fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("PlaybookStatus code 不能为空");
        }
        for (PlaybookStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 PlaybookStatus code: " + code);
    }

}
