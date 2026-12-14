package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.ExecutionSnapshotEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 执行依赖快照 Mapper。
 */
@Mapper
public interface ExecutionSnapshotMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    ExecutionSnapshotEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(ExecutionSnapshotEntity entity);

    int update(ExecutionSnapshotEntity entity);

    ExecutionSnapshotEntity findByReviewId(@Param("reviewId") Long reviewId);
}
