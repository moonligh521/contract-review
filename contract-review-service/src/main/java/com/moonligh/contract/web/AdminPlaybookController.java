package com.moonligh.contract.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.PageResponse;
import com.moonligh.consult.framework.Result;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.security.AccountIds;
import com.moonligh.contract.api.enums.*;
import com.moonligh.contract.api.playbook.*;
import com.moonligh.contract.service.PlaybookService;
import com.moonligh.contract.service.idempotency.IdempotencyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 规则包管理端 HTTP 入口。 */
@RestController
@RequestMapping("/api/contract-review/admin/playbooks")
public class AdminPlaybookController extends ControllerSupport {
    private final PlaybookService playbooks;

    public AdminPlaybookController(PlaybookService playbooks, IdempotencyService idempotency,
                                   ObjectMapper mapper) {
        super(idempotency, mapper);
        this.playbooks = playbooks;
    }

    /** create。 */

    @PostMapping
    public Result<PlaybookDetail> create(@Valid @RequestBody CreatePlaybookRequest body,
                                         HttpServletRequest request) {
        requireStaff(request);
        return idempotent(request, body, () -> playbooks.create(body, AccountIds.of(request)));
    }

    /** list。 */

    @GetMapping
    public Result<PageResponse<PlaybookDetail>> list(
            @RequestParam(required = false) Long id,
            @RequestParam(required = false) String playbookCode,
            @RequestParam(required = false) Integer contractType,
            @RequestParam(required = false) Integer stance,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        requireStaff(request);
        return Result.ok(playbooks.list(id, playbookCode,
                contractType == null ? null : EnumCodes.require(ContractType.class, contractType),
                stance == null ? null : EnumCodes.require(Stance.class, stance),
                status == null ? null : EnumCodes.require(PlaybookStatus.class, status),
                page, size));
    }

    /** get。 */

    @GetMapping("/version")
    public Result<PlaybookDetail> get(@RequestParam String playbookCode,
                                      @RequestParam int version,
                                      HttpServletRequest request) {
        requireStaff(request);
        return Result.ok(playbooks.get(playbookCode, version));
    }

    /** validate。 */

    @PostMapping("/validations")
    public Result<PlaybookValidationResult> validate(@Valid @RequestBody ValidatePlaybookRequest body,
                                                      HttpServletRequest request) {
        requireStaff(request);
        return idempotent(request, body, () -> playbooks.validate(body));
    }

    /** publish。 */

    @PostMapping("/publications")
    public Result<PlaybookDetail> publish(@Valid @RequestBody PublishPlaybookRequest body,
                                          HttpServletRequest request) {
        requireStaff(request);
        return idempotent(request, body, () -> playbooks.publish(body));
    }

    private void requireStaff(HttpServletRequest request) {
        if (!AccountIds.principal(request).staff()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID);
        }
    }
}
