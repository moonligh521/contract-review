package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * FindingKind 数字枚举。
 */
public enum FindingKind implements CodeEnum {
    /** 有条款发现 */
    CLAUSE(1, "有条款发现"),
    /** 缺失类发现 */
    ABSENCE(2, "缺失类发现");

    private final int code;
    private final String description;

    FindingKind(int code, String description) {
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
    public static FindingKind fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("FindingKind code 不能为空");
        }
        for (FindingKind value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 FindingKind code: " + code);
    }

}
