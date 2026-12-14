package com.moonligh.contract.service.idempotency;

import java.util.Optional;

/** 幂等记录存储端口。 */
public interface IdempotencyStore {
    Optional<IdempotencyRecord> find(String scope);

    IdempotencyRecord putIfAbsent(IdempotencyRecord record);

    void save(IdempotencyRecord record);
}
