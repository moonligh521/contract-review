package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.CheckCoverageEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 逐条款覆盖 Mapper。
 */
@Mapper
public interface CheckCoverageMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    CheckCoverageEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(CheckCoverageEntity entity);

    java.util.List<CheckCoverageEntity> findByReviewId(@Param("reviewId") Long reviewId);

    /**
     * 按检查执行和条款查询。
     *
     * @param checkExecutionId 检查执行
     * @param clauseId 条款
     * @return 已有覆盖，没有时为空
     */
    CheckCoverageEntity findByExecutionAndClause(@Param("checkExecutionId") Long checkExecutionId,
                                                 @Param("clauseId") Long clauseId);

    /**
     * 把待检查更新为已检查。
     *
     * @param entity 新状态
     * @return 影响行数
     */
    int updateStatus(CheckCoverageEntity entity);
}
