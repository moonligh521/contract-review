package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.RevisionEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 修订 Mapper。
 */
@Mapper
public interface RevisionMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    RevisionEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(RevisionEntity entity);

    java.util.List<RevisionEntity> findByReviewId(@Param("reviewId") Long reviewId);
}
