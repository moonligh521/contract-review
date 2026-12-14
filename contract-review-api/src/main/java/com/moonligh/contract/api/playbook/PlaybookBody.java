package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;

import java.util.ArrayList;
import java.util.List;

/**
 * 规则包正文强类型对象。仅此对象允许从 playbook.body_json 反序列化，不使用 Map。
 */
@Getter
@Setter
public class PlaybookBody {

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

    /** 免责声明 */
    private String disclaimer;

    /** 完整检查定义 */
    private List<CheckDefinitionDto> rules = new ArrayList<>();

    /** 有序检查引用 */
    private List<CheckReferenceDto> checks = new ArrayList<>();
}
