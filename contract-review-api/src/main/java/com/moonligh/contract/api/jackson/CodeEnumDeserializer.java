package com.moonligh.contract.api.jackson;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.moonligh.contract.api.enums.CodeEnum;
import com.moonligh.contract.api.enums.EnumCodes;

import java.io.IOException;

/**
 * 将 JSON 数字反序列化为枚举。
 *
 * @param <E> 枚举类型
 */
public class CodeEnumDeserializer<E extends Enum<E> & CodeEnum> extends JsonDeserializer<E> {

    private final Class<E> type;

    public CodeEnumDeserializer(Class<E> type) {
        this.type = type;
    }

    @Override
    public E deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        Integer code = p.readValueAs(Integer.class);
        return EnumCodes.require(type, code);
    }
}
