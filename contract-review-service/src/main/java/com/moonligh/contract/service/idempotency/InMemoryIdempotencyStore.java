package com.moonligh.contract.service.idempotency;

import org.springframework.stereotype.Repository;
import org.springframework.context.annotation.Profile;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** 内存幂等存储，供测试与本地。 */
@Repository
@Profile("test")
public class InMemoryIdempotencyStore implements IdempotencyStore {
    private final ConcurrentMap<String, IdempotencyRecord> records = new ConcurrentHashMap<>();

    /** find。 */

    @Override
    public Optional<IdempotencyRecord> find(String scope) {
        return Optional.ofNullable(records.get(scope));
    }

    /** putIfAbsent。 */

    @Override
    public IdempotencyRecord putIfAbsent(IdempotencyRecord record) {
        IdempotencyRecord existing = records.putIfAbsent(record.scope(), record);
        return existing == null ? record : existing;
    }

    /** save。 */

    @Override
    public void save(IdempotencyRecord record) {
        records.put(record.scope(), record);
    }
}
