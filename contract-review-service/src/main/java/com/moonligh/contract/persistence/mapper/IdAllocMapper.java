package com.moonligh.contract.persistence.mapper;

import org.apache.ibatis.annotations.Mapper;

/**
 * 显式主键分配 Mapper。
 */
@Mapper
public interface IdAllocMapper {

    /** 确保分配器行存在。 */
    int ensureRow();

    /** 递增并写入 LAST_INSERT_ID。 */
    int increment();

    /** 读取当前连接上一次分配的主键。 */
    Long lastInsertId();
}
