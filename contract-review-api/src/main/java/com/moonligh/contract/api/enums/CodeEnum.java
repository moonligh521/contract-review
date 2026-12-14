package com.moonligh.contract.api.enums;

/**
 * 数字枚举公共约定：稳定 code 从 1 开始，禁止使用 ordinal。
 */
public interface CodeEnum {

    /**
     * @return 稳定数字编码
     */
    int getCode();

    /**
     * @return 中文说明
     */
    String getDescription();
}
