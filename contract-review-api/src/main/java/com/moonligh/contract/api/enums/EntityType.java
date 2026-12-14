package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * EntityType 数字枚举。
 */
public enum EntityType implements CodeEnum {
    /** 主体名称 */
    PARTY_NAME(1, "主体名称"),
    /** 金额 */
    AMOUNT(2, "金额"),
    /** 币种 */
    CURRENCY(3, "币种"),
    /** 天数 */
    DAYS(4, "天数"),
    /** 日期 */
    DATE(5, "日期"),
    /** 比例 */
    PERCENT(6, "比例"),
    /** 责任上限 */
    LIABILITY_CAP(7, "责任上限"),
    /** 争议解决机构 */
    DISPUTE_FORUM(8, "争议解决机构");

    private final int code;
    private final String description;

    EntityType(int code, String description) {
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
    public static EntityType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("EntityType code 不能为空");
        }
        for (EntityType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 EntityType code: " + code);
    }

}
