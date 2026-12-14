package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ContractType 数字枚举。
 */
public enum ContractType implements CodeEnum {
    /** 买卖合同 */
    SALE_OF_GOODS(1, "买卖合同"),
    /** 采购合同 */
    PURCHASE(2, "采购合同"),
    /** 劳动合同 */
    LABOR(3, "劳动合同");

    private final int code;
    private final String description;

    ContractType(int code, String description) {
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
    public static ContractType fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ContractType code 不能为空");
        }
        for (ContractType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ContractType code: " + code);
    }

}
