package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.RevisionFlagEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 修订标志 Mapper。
 */
@Mapper
public interface RevisionFlagMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    RevisionFlagEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(RevisionFlagEntity entity);

    java.util.List<RevisionFlagEntity> findByRevisionId(@Param("revisionId") Long revisionId);
}
