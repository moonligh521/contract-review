package com.moonligh.contract.persistence.mapper;

import com.moonligh.contract.persistence.entity.PlaybookEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 规则包 Mapper。
 */
@Mapper
public interface PlaybookMapper {

    /**
     * 按主键查询。
     *
     * @param id 主键
     * @return 实体
     */
    PlaybookEntity findById(@Param("id") Long id);

    /**
     * 新增。
     *
     * @param entity 实体
     * @return 影响行数
     */
    int insert(PlaybookEntity entity);

    int update(PlaybookEntity entity);

    PlaybookEntity findByCodeVersion(@Param("playbookCode") String playbookCode,
                                     @Param("version") Integer version);

    java.util.List<PlaybookEntity> findAll();
}
