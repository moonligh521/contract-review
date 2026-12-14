package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * LegalBasisSnapshotStatus 数字枚举。
 */
public enum LegalBasisSnapshotStatus implements CodeEnum {
    /** 草稿 */
    DRAFT(1, "草稿"),
    /** 已复核 */
    REVIEWED(2, "已复核"),
    /** 已发布 */
    PUBLISHED(3, "已发布"),
    /** 已退役 */
    RETIRED(4, "已退役");

    private final int code;
    private final String description;

    LegalBasisSnapshotStatus(int code, String description) {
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
    public static LegalBasisSnapshotStatus fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("LegalBasisSnapshotStatus code 不能为空");
        }
        for (LegalBasisSnapshotStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 LegalBasisSnapshotStatus code: " + code);
    }

}
