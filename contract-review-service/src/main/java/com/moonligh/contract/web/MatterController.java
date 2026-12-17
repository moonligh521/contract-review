package com.moonligh.contract.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.Result;
import com.moonligh.consult.security.AccountIds;
import com.moonligh.contract.api.matter.CreateMatterRequest;
import com.moonligh.contract.api.matter.GrantMatterRequest;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.service.MatterService;
import com.moonligh.contract.service.idempotency.IdempotencyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 事项创建与查询的 HTTP 入口。 */
@RestController
@RequestMapping("/api/contract-review/matters")
public class MatterController extends ControllerSupport {
    private final MatterService matters;

    public MatterController(MatterService matters, IdempotencyService idempotency, ObjectMapper mapper) {
        super(idempotency, mapper);
        this.matters = matters;
    }

    /** create。 */

    @PostMapping
    public Result<MatterDetail> create(@Valid @RequestBody CreateMatterRequest body,
                                       HttpServletRequest request) {
        return idempotent(request, body, () -> matters.create(body, AccountIds.of(request)));
    }

    /** grant。 */

    @PostMapping("/grants")
    public Result<MatterDetail> grant(@Valid @RequestBody GrantMatterRequest body,
                                      HttpServletRequest request) {
        return idempotent(request, body, () -> {
            matters.grant(body.getMatterId(), body.getAccountId(), AccountIds.of(request));
            return matters.get(body.getMatterId(), AccountIds.of(request));
        });
    }

    /** get。 */

    @GetMapping
    public Result<MatterDetail> get(@RequestParam long matterId, HttpServletRequest request) {
        return Result.ok(matters.get(matterId, AccountIds.of(request)));
    }
}
