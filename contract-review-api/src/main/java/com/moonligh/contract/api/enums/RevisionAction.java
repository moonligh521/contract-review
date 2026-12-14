package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * RevisionAction 数字枚举。
 */
public enum RevisionAction implements CodeEnum {
    /** 替换 */
    REPLACE(1, "替换"),
    /** 插入 */
    INSERT(2, "插入"),
    /** 删除 */
    DELETE(3, "删除"),
    /** 批注 */
    COMMENT(4, "批注");

    private final int code;
    private final String description;

    RevisionAction(int code, String description) {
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
    public static RevisionAction fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("RevisionAction code 不能为空");
        }
        for (RevisionAction value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 RevisionAction code: " + code);
    }

}
