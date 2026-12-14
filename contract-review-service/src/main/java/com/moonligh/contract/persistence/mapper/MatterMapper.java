package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.MatterEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 事项 Mapper。
 */
@Mapper
public interface MatterMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    MatterEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(MatterEntity entity);

    int countDocuments(@Param("matterId") Long matterId);

    int countReviews(@Param("matterId") Long matterId);
}
