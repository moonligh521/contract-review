package com.moonligh.contract.api.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * ReviewJobStatus 数字枚举。
 */
public enum ReviewJobStatus implements CodeEnum {
    /** 待投递 */
    PENDING(1, "待投递"),
    /** 已投递 */
    SENT(2, "已投递"),
    /** 投递失败 */
    FAILED(3, "投递失败"),
    /** 发送中。投递开始后、成功落库前占用，避免另一实例再领。 */
    SENDING(4, "发送中");

    private final int code;
    private final String description;

    ReviewJobStatus(int code, String description) {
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
    public static ReviewJobStatus fromCode(Integer code) {
        if (code == null) {
            throw new IllegalArgumentException("ReviewJobStatus code 不能为空");
        }
        for (ReviewJobStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 ReviewJobStatus code: " + code);
    }

}
