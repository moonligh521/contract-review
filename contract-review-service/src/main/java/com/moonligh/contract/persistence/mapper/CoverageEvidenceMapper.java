package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.CoverageEvidenceEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 覆盖证据 Mapper。
 */
@Mapper
public interface CoverageEvidenceMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    CoverageEvidenceEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(CoverageEvidenceEntity entity);
}
