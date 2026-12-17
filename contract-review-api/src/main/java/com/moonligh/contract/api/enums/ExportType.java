package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ExportType 数字枚举。
 */
public enum ExportType implements CodeEnum {
    /** 审查包 JSON */
    REVIEW_PACKAGE_JSON(1, "审查包 JSON"),
    /** 意见书 Markdown */
    OPINION_MARKDOWN(2, "意见书 Markdown"),
    /** 修订清单 JSON */
    REVISION_LIST_JSON(3, "修订清单 JSON"),
    /** 带批注和修订的 docx */
    DOCX_REVISION(4, "文稿修订 DOCX");

    private final int code;
    private final String description;

    ExportType(int code, String description) {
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
    public static ExportType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ExportType code 不能为空");
        }
        for (ExportType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ExportType code: " + code);
    }

}
