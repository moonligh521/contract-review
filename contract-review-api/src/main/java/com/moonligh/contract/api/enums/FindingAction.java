package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * FindingAction 数字枚举。
 */
public enum FindingAction implements CodeEnum {
    /** 替换 */
    REPLACE(1, "替换"),
    /** 插入 */
    INSERT(2, "插入"),
    /** 删除 */
    DELETE(3, "删除"),
    /** 批注 */
    COMMENT(4, "批注"),
    /** 仅报告 */
    REPORT_ONLY(5, "仅报告");

    private final int code;
    private final String description;

    FindingAction(int code, String description) {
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
    public static FindingAction fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("FindingAction code 不能为空");
        }
        for (FindingAction value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 FindingAction code: " + code);
    }

}
