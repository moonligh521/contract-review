package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.MatterEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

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

    /**
     * 列出事项下的文档主键。
     *
     * @param matterId 事项
     * @return 文档主键
     */
    List<Long> findDocumentIds(@Param("matterId") Long matterId);

    /**
     * 新增读取授权。
     *
     * @param matterId 事项
     * @param accountId 被授权账号
     * @param createdBy 创建人
     * @param createdAt 授权时间
     * @return 影响行数
     */
    int insertGrant(@Param("matterId") Long matterId, @Param("accountId") String accountId,
                    @Param("createdBy") String createdBy, @Param("createdAt") java.time.LocalDateTime createdAt);

    /**
     * 统计该账号在事项上的授权行。
     *
     * @param matterId 事项
     * @param accountId 账号
     * @return 行数
     */
    int countGrant(@Param("matterId") Long matterId, @Param("accountId") String accountId);

    int countReviews(@Param("matterId") Long matterId);
}
