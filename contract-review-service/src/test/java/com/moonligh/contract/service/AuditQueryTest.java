package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.audit.AuditReadItem;
import com.moonligh.contract.persistence.entity.AuditReadEntity;
import com.moonligh.contract.persistence.mapper.AuditReadMapper;
import com.moonligh.contract.store.ContractRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditQueryTest {

    @Mock private AuditReadMapper auditReadMapper;
    @Mock private ContractRepository store;

    @Test
    void staffQueryAddsOneTrailWithoutContractText() {
        when(store.nextId()).thenReturn(8L);
        when(auditReadMapper.findRecent(100)).thenReturn(List.of());
        AuditQueryService audit = new AuditQueryService(auditReadMapper, store);
        List<AuditReadItem> rows = audit.list("acct-staff", true, "/api/contract-review/admin/audit-reads");
        ArgumentCaptor<AuditReadEntity> captor = ArgumentCaptor.forClass(AuditReadEntity.class);
        verify(auditReadMapper).insert(captor.capture());
        AuditReadEntity stored = captor.getValue();
        assertEquals("acct-staff", stored.getAccountId());
        assertEquals("/api/contract-review/admin/audit-reads", stored.getPath());
        assertFalse(rows.stream().anyMatch(row -> row.getPath() != null && row.getPath().contains("价款")));
        assertFalse(stored.getPath().contains("价款"));
    }

    @Test
    void nonStaffCannotReadAudit() {
        AuditQueryService audit = new AuditQueryService(auditReadMapper, store);
        BusinessException error = assertThrows(BusinessException.class,
                () -> audit.list("acct-user", false, "/api/contract-review/admin/audit-reads"));
        assertEquals(ErrorCode.LOGIN_REQUIRED, error.getErrorCode());
        verify(auditReadMapper, never()).insert(any());
    }
}
