package com.moonligh.contract.service.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.framework.Result;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** 写接口幂等开始、回放与完成。 */
@Service
public class IdempotencyService {
    private final IdempotencyStore store;
    private final ObjectMapper mapper;

    public IdempotencyService(IdempotencyStore store, ObjectMapper mapper) {
        this.store = store;
        this.mapper = mapper;
    }

    /** beginOrReplay。 */

    public Optional<Result<?>> beginOrReplay(String accountId, String path, String key, String digest) {
        String scope = scope(accountId, path, key);
        IdempotencyRecord candidate = new IdempotencyRecord(scope, digest, null, false);
        IdempotencyRecord current = store.putIfAbsent(candidate);
        if (!current.requestDigest().equals(digest)) {
            throw new BusinessException(ErrorCode.CONTRACT_IDEMPOTENCY_CONFLICT);
        }
        if (!current.complete()) {
            return Optional.empty();
        }
        try {
            return Optional.of(mapper.readerFor(Result.class)
                    .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(current.responseJson()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("无法读取幂等响应", e);
        }
    }

    /** complete。 */

    public void complete(String accountId, String path, String key, String digest, Result<?> result) {
        try {
            store.save(new IdempotencyRecord(scope(accountId, path, key), digest,
                    mapper.writeValueAsString(result), true));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("无法保存幂等响应", e);
        }
    }

    private String scope(String accountId, String path, String key) {
        return accountId + "|" + path + "|" + key;
    }
}
