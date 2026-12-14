package com.moonligh.contract.api.jackson;

import com.fasterxml.jackson.databind.module.SimpleModule;
import com.moonligh.contract.api.enums.CodeEnum;

/**
 * 注册所有 CodeEnum 的数字序列化。
 */
public class CodeEnumModule extends SimpleModule {

    public CodeEnumModule() {
        super("contract-review-code-enum");
        addSerializer(CodeEnum.class, new CodeEnumSerializer());
    }
}
