package com.moonligh.contract.web;

import com.moonligh.consult.framework.Result;
import com.moonligh.consult.security.AccountIds;
import com.moonligh.consult.security.AuthPrincipal;
import com.moonligh.contract.api.audit.AuditReadItem;
import com.moonligh.contract.service.AuditQueryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 审计查询。只给工作人员，并留下不含正文的记录。 */
@RestController
@RequestMapping("/api/contract-review/admin/audit-reads")
public class AdminAuditController {

    private final AuditQueryService audit;

    public AdminAuditController(AuditQueryService audit) {
        this.audit = audit;
    }

    /** 查询最近的审计留痕。 */
    @GetMapping
    public Result<List<AuditReadItem>> list(HttpServletRequest request) {
        AuthPrincipal principal = AccountIds.principal(request);
        // 工作人员才查询。非工作人员在服务里被拒绝，并且不写留痕。
        return Result.ok(audit.list(principal.accountId(), principal.staff(), request.getRequestURI()));
    }
}
