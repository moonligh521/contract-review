package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.DocumentEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 合同文档 Mapper。
 */
@Mapper
public interface DocumentMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    DocumentEntity findById(@Param("id") Long id);

    /**
     * 只读原始文件。导出写回时用。
     *
     * @param id 主键
     * @return 原始字节
     */
    byte[] findOriginalBytes(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(DocumentEntity entity);

    int update(DocumentEntity entity);

    /**
     * 找出已过保留期、尚未清空的文档。
     *
     * @param cutoff 早于该时间的文档
     * @param limit 本批上限
     * @return 文档主键
     */
    List<Long> findRetentionDue(@Param("cutoff") LocalDateTime cutoff, @Param("limit") int limit);

    /**
     * 清空原文和规范文本，并记下保留期满。审查行不删。
     *
     * @param id 文档主键
     * @param now 更新时间
     * @return 影响行数
     */
    int clearRetainedBody(@Param("id") Long id, @Param("now") LocalDateTime now);
}
