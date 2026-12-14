package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import java.util.ArrayList;
import java.util.List;

/**
 * 规则包中的检查引用。
 */
@Getter
@Setter
public class CheckReferenceDto {

    /** 检查业务编码 */
    private String checkCode;

    /** 参数覆盖；省略等同空列表 */
    private List<CheckParameterValueDto<?>> params = new ArrayList<>();
public List<CheckParameterValueDto<?>> getParams() {
        return params;
    }
}
