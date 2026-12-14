package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ReviewStage 数字枚举。
 */
public enum ReviewStage implements CodeEnum {
    /** 已入库 */
    INGESTED(1, "已入库"),
    /** 已切分 */
    SEGMENTED(2, "已切分"),
    /** 已抽取 */
    EXTRACTED(3, "已抽取"),
    /** 已判定 */
    JUDGED(4, "已判定"),
    /** 已修订 */
    REVISED(5, "已修订"),
    /** 已签核 */
    SIGNED(6, "已签核"),
    /** 失败 */
    FAILED(7, "失败");

    private final int code;
    private final String description;

    ReviewStage(int code, String description) {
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
    public static ReviewStage fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ReviewStage code 不能为空");
        }
        for (ReviewStage value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ReviewStage code: " + code);
    }

}
