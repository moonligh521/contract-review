package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.ReviewStepEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 阶段审计 Mapper。
 */
@Mapper
public interface ReviewStepMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    ReviewStepEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(ReviewStepEntity entity);

    /**
     * 按审查查询阶段记录。
     *
     * @param reviewId 审查
     * @return 阶段记录
     */
    java.util.List<ReviewStepEntity> findByReviewId(@Param("reviewId") Long reviewId);
}
