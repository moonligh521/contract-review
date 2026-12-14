package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.SignoffEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 签核 Mapper。
 */
@Mapper
public interface SignoffMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    SignoffEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(SignoffEntity entity);
}
