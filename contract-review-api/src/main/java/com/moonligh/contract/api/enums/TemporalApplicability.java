package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * TemporalApplicability 数字枚举。
 */
public enum TemporalApplicability implements CodeEnum {
    /** 时间适用 */
    APPLICABLE(1, "时间适用"),
    /** 时间不适用 */
    NOT_APPLICABLE(2, "时间不适用"),
    /** 需补充事实日期 */
    NEEDS_FACT(3, "需补充事实日期");

    private final int code;
    private final String description;

    TemporalApplicability(int code, String description) {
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
    public static TemporalApplicability fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("TemporalApplicability code 不能为空");
        }
        for (TemporalApplicability value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 TemporalApplicability code: " + code);
    }

}
