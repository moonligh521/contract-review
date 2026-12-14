package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * LegalBasisReviewDecision 数字枚举。
 */
public enum LegalBasisReviewDecision implements CodeEnum {
    /** 同意 */
    APPROVE(1, "同意"),
    /** 驳回 */
    REJECT(2, "驳回");

    private final int code;
    private final String description;

    LegalBasisReviewDecision(int code, String description) {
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
    public static LegalBasisReviewDecision fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("LegalBasisReviewDecision code 不能为空");
        }
        for (LegalBasisReviewDecision value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 LegalBasisReviewDecision code: " + code);
    }

}
