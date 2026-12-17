package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;

/**
 * 上传后的解析资源上限。超过则拒绝进入判定。
 */
final class DocumentLimits {
    /** 规范文本最长字符数。 */
    static final int MAX_CANONICAL_CHARS = 2_000_000;
    /** 来源单元最多个数。 */
    static final int MAX_SOURCE_UNITS = 20_000;
    /** 解析最长毫秒数。 */
    static final long MAX_PARSE_MILLIS = 60_000L;

    private DocumentLimits() {
    }

    /**
     * 字符数或来源单元数超过上限时拒绝。
     *
     * @param canonicalChars 规范文本字符数
     * @param sourceUnits 来源单元数
     */
    static void check(int canonicalChars, int sourceUnits) {
        // 任一上限超出就拒绝。
        if (canonicalChars > MAX_CANONICAL_CHARS || sourceUnits > MAX_SOURCE_UNITS) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_TOO_LARGE);
        }
    }

    /**
     * 解析耗时超过上限时拒绝。
     *
     * @param elapsedMillis 已用毫秒
     */
    static void checkElapsed(long elapsedMillis) {
        // 解析超时按超限拒绝。
        if (elapsedMillis > MAX_PARSE_MILLIS) {
            throw new BusinessException(ErrorCode.CONTRACT_DOCUMENT_TOO_LARGE);
        }
    }
}
