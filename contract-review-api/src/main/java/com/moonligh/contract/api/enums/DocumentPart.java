package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * DocumentPart 数字枚举。
 */
public enum DocumentPart implements CodeEnum {
    /** 正文 */
    BODY(1, "正文"),
    /** 页眉 */
    HEADER(2, "页眉"),
    /** 页脚 */
    FOOTER(3, "页脚"),
    /** 批注 */
    COMMENT(4, "批注"),
    /** 脚注 */
    FOOTNOTE(5, "脚注"),
    /** 尾注 */
    ENDNOTE(6, "尾注"),
    /** 表格 */
    TABLE(7, "表格");

    private final int code;
    private final String description;

    DocumentPart(int code, String description) {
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
    public static DocumentPart fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("DocumentPart code 不能为空");
        }
        for (DocumentPart value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 DocumentPart code: " + code);
    }

}
