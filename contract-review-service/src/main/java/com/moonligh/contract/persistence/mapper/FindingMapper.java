package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.FindingEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 发现 Mapper。
 */
@Mapper
public interface FindingMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    FindingEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(FindingEntity entity);

    java.util.List<FindingEntity> findByReviewId(@Param("reviewId") Long reviewId);
}
