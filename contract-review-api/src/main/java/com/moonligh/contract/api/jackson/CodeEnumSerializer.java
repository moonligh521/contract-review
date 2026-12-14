package com.moonligh.contract.api.jackson;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.moonligh.contract.api.enums.CodeEnum;

import java.io.IOException;

/**
 * 将数字枚举序列化为 code。
 */
public class CodeEnumSerializer extends JsonSerializer<CodeEnum> {

    @Override
    public void serialize(CodeEnum value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        gen.writeNumber(value.getCode());
    }
}
