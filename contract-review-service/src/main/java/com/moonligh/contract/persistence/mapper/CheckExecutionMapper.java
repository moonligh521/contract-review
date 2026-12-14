package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.CheckExecutionEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 检查执行 Mapper。
 */
@Mapper
public interface CheckExecutionMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    CheckExecutionEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(CheckExecutionEntity entity);

    int update(CheckExecutionEntity entity);

    java.util.List<CheckExecutionEntity> findByReviewId(@Param("reviewId") Long reviewId);
}
