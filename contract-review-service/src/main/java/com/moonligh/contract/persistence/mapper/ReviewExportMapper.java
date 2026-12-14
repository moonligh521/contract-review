package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.ReviewExportEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 导出 Mapper。
 */
@Mapper
public interface ReviewExportMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    ReviewExportEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(ReviewExportEntity entity);
}
