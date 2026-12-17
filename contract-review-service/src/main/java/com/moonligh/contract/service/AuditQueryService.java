package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.audit.AuditReadItem;
import com.moonligh.contract.persistence.entity.AuditReadEntity;
import com.moonligh.contract.persistence.mapper.AuditReadMapper;
import com.moonligh.contract.store.ContractRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** 工作人员查询审计留痕。 */
@Service
public class AuditQueryService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final int LIMIT = 100;

    private final AuditReadMapper auditReadMapper;
    private final ContractRepository store;

    public AuditQueryService(AuditReadMapper auditReadMapper, ContractRepository store) {
        this.auditReadMapper = auditReadMapper;
        this.store = store;
    }

    /**
     * 查询留痕。非工作人员不写记录。
     *
     * @param accountId 账号
     * @param staff 是否工作人员
     * @param path 请求路径
     * @return 留痕
     */
    public List<AuditReadItem> list(String accountId, boolean staff, String path) {
        // 没通过工作人员校验时不留痕。
        if (!staff) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
        AuditReadEntity row = new AuditReadEntity();
        row.setId(store.nextId());
        row.setAccountId(accountId == null ? "" : accountId);
        row.setPath(path == null ? "" : path);
        row.setQueriedAt(LocalDateTime.now(ZONE));
        // 只写入账号、路径和时间。
        auditReadMapper.insert(row);
        return toItems(auditReadMapper.findRecent(LIMIT));
    }

    private List<AuditReadItem> toItems(List<AuditReadEntity> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<AuditReadItem> items = new ArrayList<>();
        for (AuditReadEntity row : rows) {
            AuditReadItem item = new AuditReadItem();
            item.setAccountId(row.getAccountId());
            item.setPath(row.getPath());
            item.setQueriedAt(row.getQueriedAt() == null ? null : row.getQueriedAt().atZone(ZONE).toInstant());
            items.add(item);
        }
        return items;
    }
}
