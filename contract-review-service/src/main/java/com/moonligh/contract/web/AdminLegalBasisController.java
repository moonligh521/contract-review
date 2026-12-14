package com.moonligh.contract.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.PageResponse;
import com.moonligh.consult.framework.Result;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.security.AccountIds;
import com.moonligh.contract.api.enums.EnumCodes;
import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.TemporalApplicability;
import com.moonligh.contract.api.legal.*;
import com.moonligh.contract.service.LegalBasisService;
import com.moonligh.contract.service.idempotency.IdempotencyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 法条快照管理端 HTTP 入口。 */
@RestController
@RequestMapping("/api/contract-review/admin/legal-basis-snapshots")
public class AdminLegalBasisController extends ControllerSupport {
    private final LegalBasisService legal;

    public AdminLegalBasisController(LegalBasisService legal, IdempotencyService idempotency,
                                     ObjectMapper mapper) {
        super(idempotency, mapper);
        this.legal = legal;
    }

    /** create。 */

    @PostMapping
    public Result<LegalBasisSnapshotDetail> create(
            @Valid @RequestBody CreateLegalBasisSnapshotRequest body, HttpServletRequest request) {
        requireStaff(request);
        return idempotent(request, body, () -> legal.create(body, AccountIds.of(request)));
    }

    /** list。 */

    @GetMapping
    public Result<PageResponse<LegalBasisSnapshotDetail>> list(
            @RequestParam(required = false) String documentName,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Integer temporalApplicability,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        requireStaff(request);
        return Result.ok(legal.list(documentName,
                status == null ? null : EnumCodes.require(LegalBasisSnapshotStatus.class, status),
                temporalApplicability == null ? null
                        : EnumCodes.require(TemporalApplicability.class, temporalApplicability),
                page, size));
    }

    /** get。 */

    @GetMapping("/detail")
    public Result<LegalBasisSnapshotDetail> get(@RequestParam long snapshotId,
                                                HttpServletRequest request) {
        requireStaff(request);
        return Result.ok(legal.get(snapshotId));
    }

    /** review。 */

    @PostMapping("/reviews")
    public Result<LegalBasisSnapshotDetail> review(@Valid @RequestBody ReviewLegalBasisRequest body,
                                                   HttpServletRequest request) {
        requireStaff(request);
        return idempotent(request, body, () -> legal.review(body, AccountIds.of(request)));
    }

    /** publish。 */

    @PostMapping("/publications")
    public Result<LegalBasisSnapshotDetail> publish(@Valid @RequestBody PublishLegalBasisRequest body,
                                                    HttpServletRequest request) {
        requireStaff(request);
        return idempotent(request, body, () -> legal.publish(body));
    }

    /** retire。 */

    @PostMapping("/retirements")
    public Result<LegalBasisSnapshotDetail> retire(@Valid @RequestBody RetireLegalBasisRequest body,
                                                   HttpServletRequest request) {
        requireStaff(request);
        return idempotent(request, body, () -> legal.retire(body));
    }

    private void requireStaff(HttpServletRequest request) {
        if (!AccountIds.principal(request).staff()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID);
        }
    }
}
