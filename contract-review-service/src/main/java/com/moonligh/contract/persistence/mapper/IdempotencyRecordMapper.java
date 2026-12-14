package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.IdempotencyRecordEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IdempotencyRecordMapper {
    IdempotencyRecordEntity findByScope(@Param("scope") String scope);
    int insertIgnore(IdempotencyRecordEntity entity);
    int update(IdempotencyRecordEntity entity);
}
