package com.moonligh.contract.api.enums;

import java.util.HashMap;
import java.util.Map;

/**
 * 枚举编码工具：统一 fromCode，避免业务代码直接调用 ordinal。
 */
public final class EnumCodes {

    private EnumCodes() {
    }

    /**
     * 将数字编码转换为指定枚举。
     *
     * @param type 枚举类型
     * @param code 数字编码
     * @param <E> 枚举类型
     * @return 枚举值
     */
    public static <E extends Enum<E> & CodeEnum> E require(Class<E> type, Integer code) {
        if (code == null) {
            throw new IllegalArgumentException(type.getSimpleName() + " code 不能为空");
        }
        for (E value : type.getEnumConstants()) {
            if (value.getCode() == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知 " + type.getSimpleName() + " code: " + code);
    }

    /**
     * 校验同一枚举内 code 不重复。
     *
     * @param type 枚举类型
     * @param <E> 枚举类型
     */
    public static <E extends Enum<E> & CodeEnum> void assertUniqueCodes(Class<E> type) {
        Map<Integer, E> seen = new HashMap<>();
        for (E value : type.getEnumConstants()) {
            if (value.getCode() <= 0) {
                throw new IllegalStateException(type.getSimpleName() + " 存在非法 code: " + value.getCode());
            }
            E old = seen.put(value.getCode(), value);
            if (old != null) {
                throw new IllegalStateException(type.getSimpleName() + " 重复 code: " + value.getCode());
            }
        }
    }
}
