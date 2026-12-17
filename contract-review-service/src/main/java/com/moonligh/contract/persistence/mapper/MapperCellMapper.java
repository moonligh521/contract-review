package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.persistence.entity.EntityCellEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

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
     * 按文档查询单元格。
     *
     * @param documentId 文档主键
     * @return 该文档的单元格
     */
    List<EntityCellEntity> findByDocumentId(@Param("documentId") Long documentId);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(EntityCellEntity entity);

    /**
     * 更新单元格状态。
     *
     * @param id 主键
     * @param status 新状态
     * @param updatedAt 更新时间
     * @return 影响行数
     */
    int updateStatus(@Param("id") Long id, @Param("status") EntityCellStatus status,
                     @Param("updatedAt") LocalDateTime updatedAt);
}
