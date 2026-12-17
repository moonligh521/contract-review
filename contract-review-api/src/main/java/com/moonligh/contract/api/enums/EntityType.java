package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 要素单元格类型。封闭为设计里的十类。
 */
public enum EntityType implements CodeEnum {
    /** 主体名称 */
    PARTY_NAME(1, "主体名称"),
    /** 价款，单位是分 */
    PRICE_AMOUNT(2, "价款"),
    /** 付款期限，单位是天 */
    PAYMENT_PERIOD_DAYS(3, "付款期限"),
    /** 验收异议期限，单位是天 */
    ACCEPTANCE_PERIOD_DAYS(4, "验收异议期限"),
    /** 解除前补救期，单位是天 */
    CURE_PERIOD_DAYS(5, "解除前补救期"),
    /** 日违约金，万分之几 */
    DELAY_DAMAGES_DAILY_PER_10000(6, "日违约金"),
    /** 责任上限的计算基础 */
    LIABILITY_CAP_BASIS(7, "责任上限计算基础"),
    /** 小写金额，单位是分 */
    AMOUNT_IN_FIGURES(8, "小写金额"),
    /** 大写金额，单位是分 */
    AMOUNT_IN_WORDS(9, "大写金额"),
    /** 法院或仲裁机构 */
    DISPUTE_FORUM(10, "争议机构");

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
        return EnumCodes.require(EntityType.class, code);
    }

}
