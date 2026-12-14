package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.EntityCellEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 要素单元格 Mapper。
 */
@Mapper
public interface MapperCellMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    EntityCellEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(EntityCellEntity entity);
}
