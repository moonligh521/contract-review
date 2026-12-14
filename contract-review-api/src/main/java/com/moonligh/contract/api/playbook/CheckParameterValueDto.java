package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
/**
 * 检查参数覆盖值。
 */
@Getter
@Setter
public class CheckParameterValueDto<T> {

    /** 参数名 */
    private String name;

    /** 强类型覆盖值 */
    private T value;
}
