package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.AuditReadEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 审计查询留痕 Mapper。 */
@Mapper
public interface AuditReadMapper {

    /**
     * 新增一条留痕。
     *
     * @param entity 留痕
     * @return 影响行数
     */
    int insert(AuditReadEntity entity);

    /**
     * 最近的留痕。
     *
     * @param limit 上限
     * @return 留痕
     */
    List<AuditReadEntity> findRecent(@Param("limit") int limit);
}
