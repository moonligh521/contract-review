package com.moonligh.contract.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.framework.IdempotencyKeyFilter;
import com.moonligh.consult.framework.Result;
import com.moonligh.consult.framework.Digests;
import com.moonligh.consult.security.AccountIds;
import com.moonligh.contract.service.idempotency.IdempotencyService;
import jakarta.servlet.http.HttpServletRequest;

import java.util.function.Supplier;

/** 控制器幂等与账号上下文辅助。 */
abstract class ControllerSupport {
    private final IdempotencyService idempotency;
    private final ObjectMapper mapper;

    /** 构造。 */
    ControllerSupport(IdempotencyService idempotency, ObjectMapper mapper) {
        this.idempotency = idempotency;
        this.mapper = mapper;
    }

    /** 按请求体摘要做幂等。 */
    protected <T> Result<T> idempotent(HttpServletRequest request, Object body,
                                        Supplier<T> action) {
        try {
            return idempotentDigest(request, Digests.sha256Hex(mapper.writeValueAsBytes(body)), action);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.PARAM_INVALID);
        }
    }

    /** 按已算摘要做幂等。 */
    @SuppressWarnings("unchecked")
    protected <T> Result<T> idempotentDigest(HttpServletRequest request, String digest,
                                              Supplier<T> action) {
        String accountId = AccountIds.of(request);
        String key = request.getHeader(IdempotencyKeyFilter.HEADER);
        var replay = idempotency.beginOrReplay(accountId, request.getRequestURI(), key, digest);
        if (replay.isPresent()) {
            return (Result<T>) replay.get();
        }
        Result<T> result = Result.ok(action.get());
        idempotency.complete(accountId, request.getRequestURI(), key, digest, result);
        return result;
    }
}
