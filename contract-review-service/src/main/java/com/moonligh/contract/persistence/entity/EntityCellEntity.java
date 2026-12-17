package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.EntityValueType;
import com.moonligh.contract.api.enums.LiabilityCapBasis;
import com.moonligh.contract.api.enums.PartySide;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 要素单元格表实体，对应 `entity_cell`。
 */
@Getter
@Setter
public class EntityCellEntity {

    /** 主键 */
    private Long id;
    /** 文档ID */
    private Long documentId;
    /** 条款ID */
    private Long clauseId;
    /** 主体哪一方，非主体单元格为空 */
    private PartySide partySide;
    /** 要素类型 */
    private EntityType entityType;
    /** 来源 */
    private EntitySource source;
    /** 状态 */
    private EntityCellStatus status;
    /** 值类型 */
    private EntityValueType valueType;
    /** 文本值 */
    private String textValue;
    /** 数值 */
    private BigDecimal numberValue;
    /** 日期值 */
    private LocalDate dateValue;
    /** 布尔值 */
    private Boolean boolValue;
    /** 责任上限基数 */
    private LiabilityCapBasis liabilityCapBasis;
    /** 原文 */
    private String rawText;
    /** 起点 */
    private Integer charStart;
    /** 终点 */
    private Integer charEnd;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
