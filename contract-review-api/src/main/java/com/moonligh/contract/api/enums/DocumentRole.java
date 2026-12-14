package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * DocumentRole 数字枚举。
 */
public enum DocumentRole implements CodeEnum {
    /** 主合同 */
    MAIN(1, "主合同"),
    /** 附件 */
    ANNEX(2, "附件"),
    /** 补充协议 */
    SUPPLEMENT(3, "补充协议");

    private final int code;
    private final String description;

    DocumentRole(int code, String description) {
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
    public static DocumentRole fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("DocumentRole code 不能为空");
        }
        for (DocumentRole value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 DocumentRole code: " + code);
    }

}
