package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.PredicateOp;

@Getter
@Setter
public class DeterministicPredicateDto<T> {
    private EntityType entity;
    private PredicateOp op;
    private T value;
}
