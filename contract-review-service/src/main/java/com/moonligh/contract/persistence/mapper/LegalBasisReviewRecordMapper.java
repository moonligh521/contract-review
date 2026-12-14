package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.LegalBasisReviewRecordEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 法条复核记录 Mapper。
 */
@Mapper
public interface LegalBasisReviewRecordMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    LegalBasisReviewRecordEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(LegalBasisReviewRecordEntity entity);

    java.util.List<LegalBasisReviewRecordEntity> findBySnapshotId(@Param("snapshotId") Long snapshotId);
}
