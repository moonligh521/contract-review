package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.FindingLegalBasisEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 发现法条关联 Mapper。
 */
@Mapper
public interface FindingLegalBasisMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    FindingLegalBasisEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(FindingLegalBasisEntity entity);
}
