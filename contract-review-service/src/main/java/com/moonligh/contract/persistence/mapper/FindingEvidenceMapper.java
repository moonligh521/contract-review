package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.FindingEvidenceEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 发现证据 Mapper。
 */
@Mapper
public interface FindingEvidenceMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    FindingEvidenceEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(FindingEvidenceEntity entity);
}
