package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.SourceAnchorEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 来源锚点 Mapper。
 */
@Mapper
public interface SourceAnchorMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    SourceAnchorEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(SourceAnchorEntity entity);

    java.util.List<SourceAnchorEntity> findByDocumentId(@Param("documentId") Long documentId);
}
