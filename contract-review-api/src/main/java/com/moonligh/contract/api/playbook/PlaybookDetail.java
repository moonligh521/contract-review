package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.PlaybookStatus;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 规则包详情。
 */
@Getter
@Setter
public class PlaybookDetail {

    /** 自增主键 */
    private Long id;

    /** 业务编码 */
    private String playbookCode;

    /** 版本 */
    private Integer version;

    /** 合同类型 */
    private ContractType contractType;

    /** 立场 */
    private Stance stance;

    /** 口径 */
    private Posture posture;

    /** 免责声明 */
    private String disclaimer;

    /** 状态 */
    private PlaybookStatus status;

    /** 内容哈希 */
    private String contentSha256;

    /** 检查定义目录 */
    private List<CheckDefinitionDto> rules = new ArrayList<>();

    /** 有序执行配置 */
    private List<CheckReferenceDto> checks = new ArrayList<>();

    /** 创建人账号标识 */
    private String createdBy;

    /** 创建时间 */
    private Instant createdAt;

    /** 更新时间 */
    private Instant updatedAt;

    /** 发布时间 */
    private Instant publishedAt;
}
