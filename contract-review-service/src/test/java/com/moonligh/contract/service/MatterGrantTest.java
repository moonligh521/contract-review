package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.matter.CreateMatterRequest;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 创建人授权后，对方能读事项；未授权账号仍表现为事项不存在。 */
class MatterGrantTest {

    @Test
    void grantedAccountCanRead() {
        InMemoryContractStore store = new InMemoryContractStore();
        MatterService matters = new MatterService(store);
        CreateMatterRequest request = new CreateMatterRequest();
        request.setTitle("买卖事项");
        request.setContractType(ContractType.SALE_OF_GOODS);
        request.setStance(Stance.PARTY_B);
        request.setPosture(Posture.STANDARD);
        MatterDetail created = matters.create(request, "owner");
        matters.grant(created.getMatterId(), "reader", "owner");
        assertEquals(created.getMatterId(), matters.get(created.getMatterId(), "reader").getMatterId());
        assertEquals(created.getMatterId(), matters.get(created.getMatterId(), "owner").getMatterId());
        BusinessException denied = assertThrows(BusinessException.class,
                () -> matters.get(created.getMatterId(), "other"));
        assertEquals(ErrorCode.CONTRACT_MATTER_NOT_FOUND.getCode(), denied.getCode());
    }
}
