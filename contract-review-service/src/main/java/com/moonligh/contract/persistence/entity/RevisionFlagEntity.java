package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.RevisionFlag;
import java.time.LocalDateTime;

/**
 * 修订标志表实体，对应 `revision_flag`。
 */
@Getter
@Setter
public class RevisionFlagEntity {

    /** 主键 */
    private Long id;
    /** 修订ID */
    private Long revisionId;
    /** 标志 */
    private RevisionFlag flag;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
