package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.FindingEvidenceEntity;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * 发现证据 Mapper。
 */
@Mapper
public interface FindingEvidenceMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    FindingEvidenceEntity findById(@Param("id") Long id);

    /**
     * 按发现查询引用，按排序返回。
     *
     * @param findingId 发现主键
     * @return 引用行，没有时为空列表
     */
    List<FindingEvidenceEntity> findByFindingId(@Param("findingId") Long findingId);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(FindingEvidenceEntity entity);
}
