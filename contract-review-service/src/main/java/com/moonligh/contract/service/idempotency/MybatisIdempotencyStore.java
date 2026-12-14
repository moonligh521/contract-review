package com.moonligh.contract.service.idempotency;

import com.moonligh.contract.persistence.entity.IdempotencyRecordEntity;
import com.moonligh.contract.persistence.mapper.IdempotencyRecordMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** MySQL 幂等存储。 */
@Repository
@Profile("!test")
public class MybatisIdempotencyStore implements IdempotencyStore {
    private final IdempotencyRecordMapper mapper;

    public MybatisIdempotencyStore(IdempotencyRecordMapper mapper) {
        this.mapper = mapper;
    }

    /** find。 */

    @Override
    public Optional<IdempotencyRecord> find(String scope) {
        return Optional.ofNullable(toRecord(mapper.findByScope(scope)));
    }

    /** putIfAbsent。 */

    @Override
    @Transactional
    public IdempotencyRecord putIfAbsent(IdempotencyRecord record) {
        mapper.insertIgnore(toEntity(record));
        IdempotencyRecordEntity current = mapper.findByScope(record.scope());
        return toRecord(current);
    }

    /** save。 */

    @Override
    public void save(IdempotencyRecord record) {
        mapper.update(toEntity(record));
    }

    private IdempotencyRecordEntity toEntity(IdempotencyRecord record) {
        IdempotencyRecordEntity entity = new IdempotencyRecordEntity();
        entity.setScopeKey(record.scope());
        entity.setRequestDigest(record.requestDigest());
        entity.setResponseJson(record.responseJson());
        entity.setComplete(record.complete());
        return entity;
    }

    private IdempotencyRecord toRecord(IdempotencyRecordEntity entity) {
        return entity == null ? null : new IdempotencyRecord(
                entity.getScopeKey(), entity.getRequestDigest(),
                entity.getResponseJson(), Boolean.TRUE.equals(entity.getComplete()));
    }
}
