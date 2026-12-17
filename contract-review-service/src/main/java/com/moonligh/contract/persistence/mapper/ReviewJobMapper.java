package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.api.enums.ReviewJobStatus;
import com.moonligh.contract.persistence.entity.ReviewJobEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * Outbox任务 Mapper。
 */
@Mapper
public interface ReviewJobMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    ReviewJobEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(ReviewJobEntity entity);

    /**
     * 按幂等键查询。
     *
     * @param messageKey 消息键
     * @return 实体，没有时为空
     */
    ReviewJobEntity findByMessageKey(@Param("messageKey") String messageKey);

    /**
     * 更新投递状态。
     *
     * @param messageKey 消息键
     * @param status 新状态
     * @param updatedAt 更新时间
     * @return 影响行数
     */
    int updateStatus(@Param("messageKey") String messageKey,
                     @Param("expected") ReviewJobStatus expected,
                     @Param("status") ReviewJobStatus status,
                     @Param("updatedAt") java.time.LocalDateTime updatedAt);

    /**
     * 查询到点的待投递任务。
     *
     * @param status 待投递状态
     * @param now 当前时间
     * @param limit 本批上限
     * @return 任务行
     */
    java.util.List<ReviewJobEntity> findDue(@Param("status") ReviewJobStatus status,
                                            @Param("now") java.time.LocalDateTime now,
                                            @Param("limit") int limit);

    /**
     * 记下一次投递尝试。
     *
     * @param messageKey 消息键
     * @param expected 期望的当前状态
     * @param status 新状态
     * @param attemptCount 已尝试次数
     * @param nextAttemptAt 下次尝试时间
     * @param lastError 最后错误
     * @param updatedAt 更新时间
     * @return 影响行数
     */
    int recordAttempt(@Param("messageKey") String messageKey,
                      @Param("expected") ReviewJobStatus expected,
                      @Param("status") ReviewJobStatus status,
                      @Param("attemptCount") int attemptCount,
                      @Param("nextAttemptAt") java.time.LocalDateTime nextAttemptAt,
                      @Param("lastError") String lastError,
                      @Param("updatedAt") java.time.LocalDateTime updatedAt);
}
