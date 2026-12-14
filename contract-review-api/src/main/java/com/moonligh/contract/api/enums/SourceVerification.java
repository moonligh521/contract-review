package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * SourceVerification 数字枚举。
 */
public enum SourceVerification implements CodeEnum {
    /** 来源已核验 */
    VERIFIED(1, "来源已核验"),
    /** 未核验 */
    UNVERIFIED(2, "未核验"),
    /** 来源冲突 */
    CONFLICT(3, "来源冲突"),
    /** 未找到 */
    NOT_FOUND(4, "未找到");

    private final int code;
    private final String description;

    SourceVerification(int code, String description) {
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
    public static SourceVerification fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("SourceVerification code 不能为空");
        }
        for (SourceVerification value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 SourceVerification code: " + code);
    }

}
