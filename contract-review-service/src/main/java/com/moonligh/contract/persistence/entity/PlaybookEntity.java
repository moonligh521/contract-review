package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.PlaybookStatus;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import java.time.LocalDateTime;

/**
 * 规则包表实体，对应 `playbook`。
 */
@Getter
@Setter
public class PlaybookEntity {

    /** 主键 */
    private Long id;
    /** 规则包业务编码 */
    private String playbookCode;
    /** 版本 */
    private Integer version;
    /** 合同类型 */
    private ContractType contractType;
    /** 立场 */
    private Stance stance;
    /** 口径 */
    private Posture posture;
    /** 状态 */
    private PlaybookStatus status;
    /** 内容哈希 */
    private String contentSha256;
    /** 规则包JSON */
    private String bodyJson;
    /** 创建人 */
    private String createdBy;
    /** 校验时间 */
    private LocalDateTime validatedAt;
    /** 发布时间 */
    private LocalDateTime publishedAt;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
