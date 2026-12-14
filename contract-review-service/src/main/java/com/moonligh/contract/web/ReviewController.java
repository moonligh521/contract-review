package com.moonligh.contract.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.PageResponse;
import com.moonligh.consult.framework.Result;
import com.moonligh.consult.security.AccountIds;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.EnumCodes;
import com.moonligh.contract.api.export.CreateExportRequest;
import com.moonligh.contract.api.export.ExportCreated;
import com.moonligh.contract.api.export.ExportDetail;
import com.moonligh.contract.api.revision.CreateRevisionsRequest;
import com.moonligh.contract.api.revision.RevisionListResponse;
import com.moonligh.contract.api.revision.RevisionsAccepted;
import com.moonligh.contract.api.review.*;
import com.moonligh.contract.api.signoff.CreateSignOffRequest;
import com.moonligh.contract.api.signoff.SignOffResult;
import com.moonligh.contract.service.ReviewService;
import com.moonligh.contract.service.idempotency.IdempotencyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 审查、修订、签核与导出的 HTTP 入口。 */
@RestController
@RequestMapping("/api/contract-review")
public class ReviewController extends ControllerSupport {
    private final ReviewService reviews;

    public ReviewController(ReviewService reviews, IdempotencyService idempotency, ObjectMapper mapper) {
        super(idempotency, mapper);
        this.reviews = reviews;
    }

    /** create。 */

    @PostMapping("/reviews")
    public Result<ReviewAccepted> create(@Valid @RequestBody CreateReviewRequest body,
                                         HttpServletRequest request) {
        return idempotent(request, body,
                () -> reviews.create(body, AccountIds.of(request)));
    }

    /** get。 */

    @GetMapping("/reviews")
    public Result<ReviewDetail> get(@RequestParam long reviewId, HttpServletRequest request) {
        return Result.ok(reviews.get(reviewId, AccountIds.of(request)));
    }

    /** checks。 */

    @GetMapping("/reviews/checks")
    public Result<PageResponse<CheckSummary>> checks(@RequestParam long reviewId,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size,
                                                     HttpServletRequest request) {
        return Result.ok(reviews.checks(reviewId, AccountIds.of(request), page, size));
    }

    /** coverage。 */

    @GetMapping("/reviews/coverage")
    public Result<PageResponse<CoverageItem>> coverage(@RequestParam long reviewId,
                                                       @RequestParam(required = false) Long checkExecutionId,
                                                       @RequestParam(required = false) String checkCode,
                                                       @RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "20") int size,
                                                       HttpServletRequest request) {
        return Result.ok(reviews.coverage(reviewId, AccountIds.of(request),
                checkExecutionId, checkCode, page, size));
    }

    /** findings。 */

    @GetMapping("/reviews/findings")
    public Result<PageResponse<FindingItem>> findings(@RequestParam long reviewId,
                                                      @RequestParam(required = false) Integer status,
                                                      @RequestParam(required = false) Boolean redLine,
                                                      @RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "20") int size,
                                                      HttpServletRequest request) {
        CheckStatus checkStatus = status == null ? null : EnumCodes.require(CheckStatus.class, status);
        return Result.ok(reviews.findings(reviewId, AccountIds.of(request),
                checkStatus, redLine, page, size));
    }

    /** revisions。 */

    @PostMapping("/reviews/revisions")
    public Result<RevisionsAccepted> revisions(@Valid @RequestBody CreateRevisionsRequest body,
                                               HttpServletRequest request) {
        return idempotent(request, body,
                () -> reviews.createRevisions(body, AccountIds.of(request)));
    }

    /** revisions。 */

    @GetMapping("/reviews/revisions")
    public Result<RevisionListResponse> revisions(@RequestParam long reviewId,
                                                  HttpServletRequest request) {
        return Result.ok(reviews.revisions(reviewId, AccountIds.of(request)));
    }

    /** signOff。 */

    @PostMapping("/reviews/sign-offs")
    public Result<SignOffResult> signOff(@Valid @RequestBody CreateSignOffRequest body,
                                         HttpServletRequest request) {
        return idempotent(request, body,
                () -> reviews.signOff(body, AccountIds.of(request)));
    }

    /** createExport。 */

    @PostMapping("/reviews/exports")
    public Result<ExportCreated> createExport(@Valid @RequestBody CreateExportRequest body,
                                              HttpServletRequest request) {
        return idempotent(request, body,
                () -> reviews.createExport(body, AccountIds.of(request)));
    }

    /** export。 */

    @GetMapping("/exports")
    public Result<ExportDetail<?>> export(@RequestParam long exportId,
                                          HttpServletRequest request) {
        return Result.ok(reviews.export(exportId, AccountIds.of(request)));
    }
}
