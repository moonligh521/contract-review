package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * RevisionFlag 数字枚举。
 */
public enum RevisionFlag implements CodeEnum {
    /** 区间冲突 */
    OVERLAP_CONFLICT(1, "区间冲突"),
    /** 槽位未填 */
    SLOT_UNFILLED(2, "槽位未填"),
    /** 跌破必守门槛 */
    FLOOR_DROPPED(3, "跌破必守门槛"),
    /** 插入位置待确认 */
    PLACEMENT_REVIEW_REQUIRED(4, "插入位置待确认");

    private final int code;
    private final String description;

    RevisionFlag(int code, String description) {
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
    public static RevisionFlag fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("RevisionFlag code 不能为空");
        }
        for (RevisionFlag value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 RevisionFlag code: " + code);
    }

}
