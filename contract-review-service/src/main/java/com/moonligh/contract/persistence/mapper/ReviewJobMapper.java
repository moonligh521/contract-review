package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.ReviewJobEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Outbox任务 Mapper。
 */
@Mapper
public interface ReviewJobMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    ReviewJobEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(ReviewJobEntity entity);
}
