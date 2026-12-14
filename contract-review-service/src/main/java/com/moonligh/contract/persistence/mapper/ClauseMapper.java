package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.ClauseEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 条款 Mapper。
 */
@Mapper
public interface ClauseMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    ClauseEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(ClauseEntity entity);

    int update(ClauseEntity entity);

    java.util.List<ClauseEntity> findByDocumentId(@Param("documentId") Long documentId);
}
