package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ParamType;

/**
 * 检查参数声明。
 */
@Getter
@Setter
public class CheckParameterDefinitionDto<T> {

    /** 参数名 */
    private String name;

    /** 参数类型 */
    private ParamType type;

    /** 是否必填 */
    private boolean required;

    /** 参数说明 */
    private String description;

    /** 强类型默认值 */
    private T defaultValue;
}
