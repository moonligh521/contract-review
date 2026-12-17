package com.moonligh.contract.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.consult.framework.GlobalExceptionHandler;
import com.moonligh.consult.framework.IdempotencyKeyFilter;
import com.moonligh.consult.framework.IdempotencyKeyProperties;
import com.moonligh.consult.framework.TraceIdFilter;
import com.moonligh.consult.security.AccountIds;
import com.moonligh.consult.security.AuthPrincipal;
import com.moonligh.consult.security.AuthTokens;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.service.DocumentService;
import com.moonligh.contract.service.LegalBasisService;
import com.moonligh.contract.service.MatterService;
import com.moonligh.contract.service.PlaybookService;
import com.moonligh.contract.service.ReviewService;
import com.moonligh.contract.service.idempotency.IdempotencyService;
import com.moonligh.contract.service.idempotency.InMemoryIdempotencyStore;
import com.moonligh.contract.store.InMemoryContractStore;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiContractRound1Test {

    private static final String ACCOUNT = "acct-round1";
    private final AtomicInteger keys = new AtomicInteger();
    private MockMvc mvc;
    private ObjectMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .registerModule(new CodeEnumModule());
        InMemoryContractStore store = new InMemoryContractStore();
        IdempotencyService idempotency = new IdempotencyService(new InMemoryIdempotencyStore(), mapper);
        MatterService matters = new MatterService(store);
        DocumentService documents = new DocumentService(store);
        PlaybookService playbooks = new PlaybookService(store, mapper);
        playbooks.seed();
        ReviewService reviews = new ReviewService(store, playbooks, mapper);
        LegalBasisService legal = new LegalBasisService(store, mapper);

        Filter accountFilter = (request, response, chain) -> {
            String accountId = ((jakarta.servlet.http.HttpServletRequest) request)
                    .getHeader(AuthTokens.ACCOUNT_HEADER);
            AccountIds.bind((jakarta.servlet.http.HttpServletRequest) request,
                    new AuthPrincipal(accountId == null ? ACCOUNT : accountId, "", AuthPrincipal.STAFF));
            chain.doFilter(request, response);
        };
        IdempotencyKeyProperties properties = IdempotencyKeyProperties.of("/api/contract-review/");
        properties.setMinLength(8);
        properties.setMaxLength(128);
        mvc = MockMvcBuilders.standaloneSetup(
                        new MatterController(matters, idempotency, mapper),
                        new DocumentController(documents, idempotency, mapper),
                        new ReviewController(reviews, idempotency, mapper),
                        new AdminPlaybookController(playbooks, idempotency, mapper),
                        new AdminLegalBasisController(legal, idempotency, mapper))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new TraceIdFilter(), new IdempotencyKeyFilter(properties, mapper), accountFilter)
                .build();
    }

    @Test
    void resultShapeAndMissingIdempotencyKey() throws Exception {
        mvc.perform(post("/api/contract-review/matters")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(matterJson("missing key")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").exists())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.traceId").exists());

        mvc.perform(post("/api/contract-review/matters")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(matterJson("shape")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.data.matterId").isNumber())
                .andExpect(jsonPath("$.traceId").exists())
                .andExpect(header().exists(TraceIdFilter.HEADER));
    }

    @Test
    void sameKeyWithSameRequestReplaysMatter() throws Exception {
        String key = key();
        Matter first = createMatter(key, "replay");
        Matter replay = createMatter(key, "replay");
        org.junit.jupiter.api.Assertions.assertEquals(first.matterId, replay.matterId);
    }

    @Test
    void sameKeyWithDifferentRequestConflicts() throws Exception {
        String key = key();
        createMatter(key, "first");
        mvc.perform(post("/api/contract-review/matters")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(matterJson("different")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5110));
    }

    @Test
    void notFoundAndBadFileTypeUseContractCodes() throws Exception {
        mvc.perform(get("/api/contract-review/matters")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .queryParam("matterId", "999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5101));

        long matterId = createMatter(key(), "file").matterId;
        MockMultipartFile file = new MockMultipartFile(
                "file", "contract.pdf", "application/pdf", "%PDF".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/contract-review/matters/documents")
                        .file(file)
                        .param("matterId", Long.toString(matterId))
                        .param("role", "1")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5120));
    }

    @Test
    void crossAccountMatterAccessIsHidden() throws Exception {
        long matterId = createMatter(key(), "owned").matterId;
        mvc.perform(get("/api/contract-review/matters")
                        .header(AuthTokens.ACCOUNT_HEADER, "another-account")
                        .queryParam("matterId", Long.toString(matterId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5101));
    }

    @Test
    void oversizedDocumentUsesContractCode() throws Exception {
        long matterId = createMatter(key(), "large-file").matterId;
        MockMultipartFile file = new MockMultipartFile(
                "file", "contract.txt", "text/plain",
                new byte[(int) DocumentService.MAX_SIZE + 1]);
        mvc.perform(multipart("/api/contract-review/matters/documents")
                        .file(file)
                        .param("matterId", Long.toString(matterId))
                        .param("role", "1")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5121));
    }

    @Test
    void deterministicReviewRevisionAndRedLineSignOffFlow() throws Exception {
        Flow flow = createJudgedReview("付款期限为九十日。\n\n双方赔偿责任均不超过合同价款。");

        mvc.perform(get("/api/contract-review/reviews/findings")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .queryParam("reviewId", Long.toString(flow.reviewId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].checkCode", hasItem("payment-days")))
                .andExpect(jsonPath("$.data.items[*].checkCode", hasItem("liability-cap")));

        mvc.perform(post("/api/contract-review/reviews/revisions")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewId\":" + flow.reviewId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value(5));

        MvcResult revisions = mvc.perform(get("/api/contract-review/reviews/revisions")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .queryParam("reviewId", Long.toString(flow.reviewId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(greaterThanOrEqualTo(1))))
                .andReturn();
        String hash = mapper.readTree(revisions.getResponse().getContentAsString())
                .path("data").path("reviewPackageSha256").asText();

        mvc.perform(post("/api/contract-review/reviews/sign-offs")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signOffJson(flow.reviewId, hash, false, "同意签核")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5150));

        mvc.perform(post("/api/contract-review/reviews/sign-offs")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signOffJson(flow.reviewId, hash, true, "已充分审阅并确认全部红线风险")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value(2));
    }

    @Test
    void returnedReviewGoesBackToJudgedAndCannotExport() throws Exception {
        Flow flow = createJudgedReview("付款期限为九十日。");
        mvc.perform(post("/api/contract-review/reviews/revisions")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewId\":" + flow.reviewId + "}"))
                .andExpect(status().isOk());
        String hash = reviewHash(flow.reviewId);

        mvc.perform(post("/api/contract-review/reviews/sign-offs")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signOffJson(flow.reviewId, hash, 2, false, "退回重新审查")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value(3));

        mvc.perform(get("/api/contract-review/reviews")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .queryParam("reviewId", Long.toString(flow.reviewId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value(4));

        mvc.perform(post("/api/contract-review/reviews/exports")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewId\":" + flow.reviewId + ",\"type\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5152));
    }

    @Test
    void packageHashMismatchAndSignedReviewCannotRerun() throws Exception {
        Flow flow = createJudgedReview("付款期限为90日。\n\n赔偿责任均不超过合同价款。");
        mvc.perform(post("/api/contract-review/reviews/revisions")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewId\":" + flow.reviewId + "}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/contract-review/reviews/sign-offs")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signOffJson(flow.reviewId, "0".repeat(64), true,
                                "已充分审阅并确认全部红线风险")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5112));

        String hash = reviewHash(flow.reviewId);
        mvc.perform(post("/api/contract-review/reviews/sign-offs")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signOffJson(flow.reviewId, hash, true,
                                "已充分审阅并确认全部红线风险")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(post("/api/contract-review/reviews")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewJson(flow.matterId, flow.documentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5111));
    }

    @Test
    void playbookListUsesOneBasedPage() throws Exception {
        mvc.perform(get("/api/contract-review/admin/playbooks")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .queryParam("page", "1")
                        .queryParam("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].playbookCode").value("example-sale"));
    }

    @Test
    void draftPlaybookCannotPublish() throws Exception {
        String create = """
                {"playbookCode":"draft-only","version":1,"contractType":1,
                 "stance":2,"posture":2,"disclaimer":"test","rules":[],"checks":[]}
                """;
        MvcResult created = mvc.perform(post("/api/contract-review/admin/playbooks")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(create))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value(1))
                .andReturn();
        String hash = mapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("contentSha256").asText();

        mvc.perform(post("/api/contract-review/admin/playbooks/publications")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playbookCode\":\"draft-only\",\"version\":1," +
                                "\"expectedContentSha256\":\"" + hash + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5131));
    }

    @Test
    void draftLegalBasisCannotPublish() throws Exception {
        String create = """
                {"documentName":"示例法","issuingAuthority":"示例机关","articleNumber":"1",
                 "originalText":"示例条文","promulgationDate":"2026-01-01",
                 "effectiveDate":"2026-01-01","sourceUrl":"https://example.test/law",
                 "versionNo":"2026"}
                """;
        MvcResult created = mvc.perform(post("/api/contract-review/admin/legal-basis-snapshots")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(create))
                .andExpect(status().isOk())
                .andReturn();
        long snapshotId = mapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("snapshotId").asLong();
        String hash = mapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("contentSha256").asText();

        mvc.perform(post("/api/contract-review/admin/legal-basis-snapshots/publications")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"snapshotId\":" + snapshotId
                                + ",\"expectedContentSha256\":\"" + hash + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(5132));
    }

    private Flow createJudgedReview(String text) throws Exception {
        long matterId = createMatter(key(), "review").matterId;
        MockMultipartFile file = new MockMultipartFile(
                "file", "contract.txt", "text/plain", text.getBytes(StandardCharsets.UTF_8));
        MvcResult uploaded = mvc.perform(multipart("/api/contract-review/matters/documents")
                        .file(file)
                        .param("matterId", Long.toString(matterId))
                        .param("role", "1")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.parseStatus").value(3))
                .andReturn();
        long documentId = mapper.readTree(uploaded.getResponse().getContentAsString())
                .path("data").path("documentId").asLong();
        MvcResult reviewed = mvc.perform(post("/api/contract-review/reviews")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewJson(matterId, documentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value(4))
                .andReturn();
        long reviewId = mapper.readTree(reviewed.getResponse().getContentAsString())
                .path("data").path("reviewId").asLong();
        return new Flow(matterId, documentId, reviewId);
    }

    private Matter createMatter(String key, String title) throws Exception {
        MvcResult result = mvc.perform(post("/api/contract-review/matters")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .header(IdempotencyKeyFilter.HEADER, key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(matterJson(title)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();
        return new Matter(mapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("matterId").asLong());
    }

    private String reviewHash(long reviewId) throws Exception {
        MvcResult result = mvc.perform(get("/api/contract-review/reviews/revisions")
                        .header(AuthTokens.ACCOUNT_HEADER, ACCOUNT)
                        .queryParam("reviewId", Long.toString(reviewId)))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("reviewPackageSha256").asText();
    }

    private String matterJson(String title) {
        return "{\"title\":\"" + title + "\",\"contractType\":1,\"stance\":2,\"posture\":2}";
    }

    private String reviewJson(long matterId, long documentId) {
        return "{\"matterId\":" + matterId + ",\"documentId\":" + documentId +
                ",\"playbookCode\":\"example-sale\",\"playbookVersion\":1}";
    }

    private String signOffJson(long reviewId, String hash, boolean acknowledge, String comment) {
        return signOffJson(reviewId, hash, 1, acknowledge, comment);
    }

    private String signOffJson(long reviewId, String hash, int decision,
                               boolean acknowledge, String comment) {
        return "{\"reviewId\":" + reviewId + ",\"decision\":" + decision
                + ",\"comment\":\"" + comment +
                "\",\"reviewPackageSha256\":\"" + hash + "\",\"acknowledgeRedLines\":" +
                acknowledge + "}";
    }

    private String key() {
        return "round1-key-" + keys.incrementAndGet();
    }

    private record Matter(long matterId) {
    }

    private record Flow(long matterId, long documentId, long reviewId) {
    }
}
