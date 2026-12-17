package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 要素单元格状态。单来源、两边一致或冲突。
 */
public enum EntityCellStatus implements CodeEnum {
    /** 只有一边有值 */
    SINGLE_SOURCE(1, "单来源"),
    /** 解析器和模型归一化相同 */
    CONFIRMED(2, "两边一致"),
    /** 两边归一化不同 */
    CONFLICT(3, "冲突");

    private final int code;
    private final String description;

    EntityCellStatus(int code, String description) {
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
    public static EntityCellStatus fromCode(Integer code) {
        return EnumCodes.require(EntityCellStatus.class, code);
    }

}
