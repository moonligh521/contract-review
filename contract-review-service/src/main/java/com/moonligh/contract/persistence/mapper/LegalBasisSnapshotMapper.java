package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.LegalBasisSnapshotEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 法条快照 Mapper。
 */
@Mapper
public interface LegalBasisSnapshotMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    LegalBasisSnapshotEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(LegalBasisSnapshotEntity entity);

    int update(LegalBasisSnapshotEntity entity);

    java.util.List<LegalBasisSnapshotEntity> findAll();
}
