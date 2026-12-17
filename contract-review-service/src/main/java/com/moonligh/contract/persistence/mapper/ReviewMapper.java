package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.ReviewEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 审查 Mapper。
 */
@Mapper
public interface ReviewMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    ReviewEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(ReviewEntity entity);

    int update(ReviewEntity entity);

    java.util.List<ReviewEntity> findAll();

    /**
     * 给这份文档的审查记下保留期满。不删除审查行。
     *
     * @param documentId 文档主键
     * @param now 更新时间
     * @return 影响行数
     */
    int markRetentionExpired(@Param("documentId") Long documentId, @Param("now") LocalDateTime now);
}
