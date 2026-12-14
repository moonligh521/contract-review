package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * EntityCellStatus 数字枚举。
 */
public enum EntityCellStatus implements CodeEnum {
    /** 候选 */
    CANDIDATE(1, "候选"),
    /** 已接受 */
    ACCEPTED(2, "已接受"),
    /** 已拒绝 */
    REJECTED(3, "已拒绝"),
    /** 冲突 */
    CONFLICT(4, "冲突");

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
        if (code == null) {
            throw new IllegalArgumentException("EntityCellStatus code 不能为空");
        }
        for (EntityCellStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 EntityCellStatus code: " + code);
    }

}
