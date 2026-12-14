package com.moonligh.contract.api.matter;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * 创建事项请求。
 */
@Getter
@Setter
public class CreateMatterRequest {

    /** 事项标题 */
    @NotNull
    @Size(min = 1, max = 200)
    private String title;

    /** 合同类型数字编码 */
    @NotNull
    private ContractType contractType;

    /** 立场数字编码 */
    @NotNull
    private Stance stance;

    /** 口径数字编码 */
    @NotNull
    private Posture posture;

    /** 法律适用基准日 */
    private LocalDate legalAsOfDate;
}
