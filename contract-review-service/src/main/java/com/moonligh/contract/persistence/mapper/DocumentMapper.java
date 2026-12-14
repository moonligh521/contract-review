package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.DocumentEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 合同文档 Mapper。
 */
@Mapper
public interface DocumentMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    DocumentEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(DocumentEntity entity);

    int update(DocumentEntity entity);
}
