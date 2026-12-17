package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.security.AuthPrincipal;
import com.moonligh.consult.security.AuthTokens;
import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.yaml.snakeyaml.Yaml;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 按前端方式调用本机端口上的真实 HTTP，再查挂号同一套 MySQL。
 * MySQL、Redis、Redisson、RocketMQ、XXL-JOB 的地址和口令都读挂号的 application-local.yml。
 * 库名用 contract_review。模型核验用已有的本地示例。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FrontendHttpStackTest.LocalVerifier.class)
@EnabledIfSystemProperty(named = "it.mysql", matches = "true")
class FrontendHttpStackTest {

    private static final String DATA_KEY = "0123456789abcdef0123456789abcdef";
    private static final String BUILD = "it-20261217";
    private static final String OWNER = "it-owner";
    private static final String OTHER = "it-other";
    private static final String STAFF = "it-staff";
    private static final String CLAUSE = "第一条 双方赔偿责任均不超过合同价款。";
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final byte[] ENC_PREFIX = "enc1:".getBytes(StandardCharsets.UTF_8);

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AuthTokens tokens;

    @Autowired
    private Environment environment;

    @Autowired
    private RedissonClient redisson;

    @Autowired
    private XxlJobSpringExecutor xxlJobExecutor;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @DynamicPropertySource
    static void registrationStack(DynamicPropertyRegistry registry) throws Exception {
        Registration registration = Registration.load();
        registration.ensureContractReviewDatabase();
        registry.add("spring.datasource.url", registration::contractReviewUrl);
        registry.add("spring.datasource.username", registration::username);
        registry.add("spring.datasource.password", registration::password);
        registry.add("spring.datasource.hikari.minimum-idle", () -> "1");
        registry.add("spring.datasource.hikari.maximum-pool-size", () -> "4");
        registry.add("spring.data.redis.host", registration::redisHost);
        registry.add("spring.data.redis.port", registration::redisPort);
        registry.add("spring.data.redis.password", registration::redisPassword);
        registry.add("rocketmq.name-server", registration::nameServer);
        registry.add("consult.redisson.enabled", () -> "true");
        registry.add("consult.xxl.enabled", registration::xxlEnabled);
        registry.add("consult.xxl.admin-addresses", registration::xxlAdmin);
        registry.add("consult.xxl.access-token", registration::xxlToken);
        registry.add("consult.xxl.appname", () -> "contract-review");
        registry.add("consult.xxl.port", () -> "19995");
        registry.add("contract.data-key", () -> DATA_KEY);
        registry.add("contract.application-build", () -> BUILD);
        registry.add("contract.retention-days", () -> "0");
    }

    @Test
    void registrationMiddlewareIsLive() {
        String redisHost = environment.getProperty("spring.data.redis.host");
        String databaseUrl = environment.getProperty("spring.datasource.url");
        String nameServer = environment.getProperty("rocketmq.name-server");
        String admin = environment.getProperty("consult.xxl.admin-addresses");
        assertFalse("127.0.0.1".equals(redisHost));
        assertTrue(databaseUrl.contains("://" + redisHost + ":"));
        assertTrue(databaseUrl.contains("/contract_review"));
        assertEquals(redisHost + ":9876", nameServer);
        assertTrue(admin.startsWith("http://" + redisHost + ":"));
        assertEquals("true", environment.getProperty("consult.xxl.enabled"));
        assertEquals("contract-review", environment.getProperty("consult.xxl.appname"));
        assertTrue(xxlJobExecutor != null);
        RBucket<String> bucket = redisson.getBucket("contract-review:it:ping");
        bucket.set("ok", 30, TimeUnit.SECONDS);
        try {
            assertEquals("ok", bucket.get());
        } finally {
            bucket.delete();
        }
    }

    @Test
    void missingBearerCannotCreateMatter() throws Exception {
        int before = count("SELECT COUNT(*) FROM matter WHERE title = ?", "no-token");
        JsonNode body = postJson("/api/contract-review/matters", key(), null, matter("no-token", 1, 2, 2, "2020-01-01"));
        assertEquals(1201, body.path("code").asInt());
        assertEquals(before, count("SELECT COUNT(*) FROM matter WHERE title = ?", "no-token"));
    }

    @Test
    void accountHeaderAloneCannotCreateMatter() throws Exception {
        int before = count("SELECT COUNT(*) FROM matter WHERE title = ?", "header-only");
        HttpRequest request = HttpRequest.newBuilder(uri("/api/contract-review/matters"))
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", key())
                .header("X-Account-Id", OWNER)
                .POST(HttpRequest.BodyPublishers.ofString(matter("header-only", 1, 2, 2, "2020-01-01")))
                .build();
        JsonNode body = send(request);
        assertEquals(1201, body.path("code").asInt());
        assertEquals(before, count("SELECT COUNT(*) FROM matter WHERE title = ?", "header-only"));
    }

    @Test
    void oneCharacterTitleIsStored() throws Exception {
        long id = createMatter("测", 1, 2, 2, "2020-01-01");
        assertEquals("测", text("SELECT title FROM matter WHERE id = ?", id));
        assertEquals(1, count("SELECT contract_type FROM matter WHERE id = ?", id));
        assertEquals(2, count("SELECT stance FROM matter WHERE id = ?", id));
        assertEquals(2, count("SELECT posture FROM matter WHERE id = ?", id));
        assertEquals("2020-01-01", text("SELECT legal_as_of_date FROM matter WHERE id = ?", id));
        assertEquals(OWNER, text("SELECT created_by FROM matter WHERE id = ?", id));
    }

    @Test
    void titleOfTwoHundredCharactersIsStored() throws Exception {
        String title = "测".repeat(200);
        long id = createMatter(title, 1, 1, 1, null);
        assertEquals(200, text("SELECT title FROM matter WHERE id = ?", id).length());
    }

    @Test
    void titleOfTwoHundredOneCharactersIsRejected() throws Exception {
        String title = "测".repeat(201);
        JsonNode body = postJson("/api/contract-review/matters", key(), bearer(OWNER), matter(title, 1, 1, 1, null));
        assertEquals(400, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM matter WHERE title = ?", title));
    }

    @Test
    void blankTitleIsRejected() throws Exception {
        JsonNode body = postJson("/api/contract-review/matters", key(), bearer(OWNER), matter("   ", 1, 1, 1, null));
        assertEquals(1002, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM matter WHERE title = ?", "   "));
    }

    @Test
    void unknownContractTypeIsRejected() throws Exception {
        JsonNode body = postJson("/api/contract-review/matters", key(), bearer(OWNER), matter("bad-type", 9, 1, 1, null));
        assertEquals(400, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM matter WHERE title = ?", "bad-type"));
    }

    @Test
    void omittedLegalDateStoresToday() throws Exception {
        long id = createMatter("date-open", 2, 3, 1, null);
        assertEquals(LocalDate.now(SHANGHAI).toString(), text("SELECT legal_as_of_date FROM matter WHERE id = ?", id));
        assertEquals(2, count("SELECT contract_type FROM matter WHERE id = ?", id));
        assertEquals(3, count("SELECT stance FROM matter WHERE id = ?", id));
    }

    @Test
    void idempotencyKeyOfSevenIsRejected() throws Exception {
        JsonNode body = postJson("/api/contract-review/matters", "it23456", bearer(OWNER), matter("key7", 1, 1, 1, null));
        assertEquals(1002, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM matter WHERE title = ?", "key7"));
    }

    @Test
    void idempotencyKeyOfEightCreatesOneRow() throws Exception {
        String idem = "it" + Long.toString(System.nanoTime(), 36);
        idem = idem.substring(0, 8);
        JsonNode body = postJson("/api/contract-review/matters", idem, bearer(OWNER), matter("key8", 1, 1, 1, null));
        assertEquals(200, body.path("code").asInt());
        long id = body.path("data").path("matterId").asLong();
        assertEquals(1, count("SELECT COUNT(*) FROM matter WHERE id = ?", id));
    }

    @Test
    void idempotencyKeyOfOneHundredTwentyEightReplaysSameMatter() throws Exception {
        String suffix = Long.toString(System.nanoTime(), 36);
        String idem = (suffix + "k".repeat(128)).substring(0, 128);
        String title = "key128-" + suffix;
        long first = postJson("/api/contract-review/matters", idem, bearer(OWNER), matter(title, 1, 1, 1, null))
                .path("data").path("matterId").asLong();
        long second = postJson("/api/contract-review/matters", idem, bearer(OWNER), matter(title, 1, 1, 1, null))
                .path("data").path("matterId").asLong();
        assertEquals(first, second);
        assertEquals(1, count("SELECT COUNT(*) FROM matter WHERE title = ?", title));
    }

    @Test
    void idempotencyKeyOfOneHundredTwentyNineIsRejected() throws Exception {
        JsonNode body = postJson("/api/contract-review/matters", "k".repeat(129), bearer(OWNER), matter("key129", 1, 1, 1, null));
        assertEquals(1002, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM matter WHERE title = ?", "key129"));
    }

    @Test
    void sameKeyWithDifferentTitleConflicts() throws Exception {
        String idem = key();
        long id = createMatter("same-key", 1, 1, 1, null, idem);
        JsonNode body = postJson("/api/contract-review/matters", idem, bearer(OWNER), matter("same-key-other", 1, 1, 1, null));
        assertEquals(5110, body.path("code").asInt());
        assertEquals(1, count("SELECT COUNT(*) FROM matter WHERE id = ?", id));
        assertEquals(0, count("SELECT COUNT(*) FROM matter WHERE title = ?", "same-key-other"));
    }

    @Test
    void otherAccountReadsMatterOnlyAfterGrant() throws Exception {
        long id = createMatter("grant-me", 1, 2, 2, "2020-01-01");
        JsonNode hidden = get("/api/contract-review/matters?matterId=" + id, bearer(OTHER));
        assertEquals(5101, hidden.path("code").asInt());
        JsonNode granted = postJson("/api/contract-review/matters/grants", key(), bearer(OWNER),
                "{\"matterId\":" + id + ",\"accountId\":\"" + OTHER + "\"}");
        assertEquals(200, granted.path("code").asInt());
        JsonNode visible = get("/api/contract-review/matters?matterId=" + id, bearer(OTHER));
        assertEquals(200, visible.path("code").asInt());
        assertEquals(id, visible.path("data").path("matterId").asLong());
        assertEquals(1, count("SELECT COUNT(*) FROM matter_grant WHERE matter_id = ? AND account_id = ?", id, OTHER));
    }

    @Test
    void blankGrantAccountIsRejected() throws Exception {
        long id = createMatter("grant-blank", 1, 1, 1, null);
        JsonNode body = postJson("/api/contract-review/matters/grants", key(), bearer(OWNER),
                "{\"matterId\":" + id + ",\"accountId\":\"\"}");
        assertEquals(400, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM matter_grant WHERE matter_id = ?", id));
    }

    @Test
    void emptyFileDoesNotStoreDocument() throws Exception {
        long matterId = createMatter("empty-file", 1, 2, 2, null);
        JsonNode body = upload(matterId, 1, "contract.txt", new byte[0], bearer(OWNER));
        assertEquals(1002, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM document WHERE matter_id = ?", matterId));
    }

    @Test
    void pdfDoesNotStoreDocument() throws Exception {
        long matterId = createMatter("pdf-file", 1, 2, 2, null);
        JsonNode body = upload(matterId, 1, "contract.pdf", "%PDF".getBytes(StandardCharsets.UTF_8), bearer(OWNER));
        assertEquals(5120, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM document WHERE matter_id = ?", matterId));
    }

    @Test
    void roleThreeIsStoredAndRoleFourIsRejected() throws Exception {
        long matterId = createMatter("role-edge", 1, 2, 2, null);
        JsonNode stored = upload(matterId, 3, "annex.txt", "附件一句。".getBytes(StandardCharsets.UTF_8), bearer(OWNER));
        assertEquals(200, stored.path("code").asInt());
        long documentId = stored.path("data").path("documentId").asLong();
        assertEquals(3, count("SELECT role FROM document WHERE id = ?", documentId));
        int before = count("SELECT COUNT(*) FROM document WHERE matter_id = ?", matterId);
        JsonNode rejected = upload(matterId, 4, "bad.txt", CLAUSE.getBytes(StandardCharsets.UTF_8), bearer(OWNER));
        assertEquals(400, rejected.path("code").asInt());
        assertEquals(before, count("SELECT COUNT(*) FROM document WHERE matter_id = ?", matterId));
    }

    @Test
    void fileOverContainerLimitIsRejected() throws Exception {
        // 容器默认整请求 10MB。超过后到不了服务里的 20MB 校验，前端看到 500，库里没有文档。
        long matterId = createMatter("too-big", 1, 2, 2, null);
        byte[] bytes = new byte[10 * 1024 * 1024 + 1];
        JsonNode body = upload(matterId, 1, "contract.txt", bytes, bearer(OWNER));
        assertEquals(500, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM document WHERE matter_id = ?", matterId));
    }

    @Test
    void uploadedTextIsCiphertextAndFindingQuoteRoundTrips() throws Exception {
        long matterId = createMatter("cipher", 1, 2, 2, "2020-01-01");
        byte[] plain = CLAUSE.getBytes(StandardCharsets.UTF_8);
        JsonNode uploaded = upload(matterId, 1, "contract.txt", plain, bearer(OWNER));
        assertEquals(200, uploaded.path("code").asInt());
        long documentId = uploaded.path("data").path("documentId").asLong();
        byte[] stored = jdbc.queryForObject("SELECT original_bytes FROM document WHERE id = ?", byte[].class, documentId);
        assertFalse(Arrays.equals(plain, stored));
        assertTrue(stored.length > ENC_PREFIX.length);
        assertArrayEquals(ENC_PREFIX, Arrays.copyOf(stored, ENC_PREFIX.length));
        assertEquals(3, count("SELECT parse_status FROM document WHERE id = ?", documentId));
        JsonNode detail = get("/api/contract-review/documents?documentId=" + documentId, bearer(OWNER));
        assertEquals(200, detail.path("code").asInt());
        assertEquals(documentId, detail.path("data").path("documentId").asLong());

        JsonNode created = postJson("/api/contract-review/reviews", key(), bearer(OWNER),
                "{\"matterId\":" + matterId + ",\"documentId\":" + documentId
                        + ",\"playbookCode\":\"example-sale\",\"playbookVersion\":1}");
        assertEquals(200, created.path("code").asInt());
        long reviewId = created.path("data").path("reviewId").asLong();
        int stage = waitStage(reviewId);
        assertEquals(4, stage, jobError(reviewId));
        JsonNode findings = get("/api/contract-review/reviews/findings?reviewId=" + reviewId, bearer(OWNER));
        assertEquals(200, findings.path("code").asInt());
        assertTrue(quotes(findings).contains(CLAUSE));
        List<String> rows = jdbc.query(
                "SELECT fe.quote FROM finding_evidence fe INNER JOIN finding f ON f.id = fe.finding_id WHERE f.review_id = ?",
                (rs, n) -> rs.getString(1), reviewId);
        assertTrue(rows.contains(CLAUSE));
        assertEquals(BUILD, text("SELECT app_build_version FROM execution_snapshot WHERE review_id = ?", reviewId));
    }

    @Test
    void playbookVersionZeroIsRejected() throws Exception {
        long matterId = createMatter("ver0", 1, 2, 2, null);
        long documentId = uploadReady(matterId);
        JsonNode body = postJson("/api/contract-review/reviews", key(), bearer(OWNER),
                "{\"matterId\":" + matterId + ",\"documentId\":" + documentId
                        + ",\"playbookCode\":\"example-sale\",\"playbookVersion\":0}");
        assertEquals(400, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM review WHERE document_id = ?", documentId));
    }

    @Test
    void blankPlaybookCodeIsRejected() throws Exception {
        long matterId = createMatter("code-blank", 1, 2, 2, null);
        long documentId = uploadReady(matterId);
        JsonNode body = postJson("/api/contract-review/reviews", key(), bearer(OWNER),
                "{\"matterId\":" + matterId + ",\"documentId\":" + documentId
                        + ",\"playbookCode\":\"\",\"playbookVersion\":1}");
        assertEquals(400, body.path("code").asInt());
        assertEquals(0, count("SELECT COUNT(*) FROM review WHERE document_id = ?", documentId));
    }

    @Test
    void nonStaffAuditDoesNotInsert() throws Exception {
        int before = count("SELECT COUNT(*) FROM audit_read WHERE account_id = ?", OWNER);
        JsonNode body = get("/api/contract-review/admin/audit-reads", bearer(OWNER));
        assertEquals(1201, body.path("code").asInt());
        assertEquals(before, count("SELECT COUNT(*) FROM audit_read WHERE account_id = ?", OWNER));
    }

    @Test
    void staffAuditInsertsPathWithoutContractText() throws Exception {
        int before = count("SELECT COUNT(*) FROM audit_read WHERE account_id = ?", STAFF);
        JsonNode body = get("/api/contract-review/admin/audit-reads", bearer(STAFF, AuthPrincipal.STAFF));
        assertEquals(200, body.path("code").asInt());
        assertEquals(before + 1, count("SELECT COUNT(*) FROM audit_read WHERE account_id = ?", STAFF));
        String path = text(
                "SELECT request_path FROM audit_read WHERE account_id = ? ORDER BY id DESC LIMIT 1", STAFF);
        assertEquals("/api/contract-review/admin/audit-reads", path);
        assertFalse(path.contains("赔偿"));
    }

    private long createMatter(String title, int contractType, int stance, int posture, String legalDate) throws Exception {
        return createMatter(title, contractType, stance, posture, legalDate, key());
    }

    private long createMatter(String title, int contractType, int stance, int posture, String legalDate, String idem) throws Exception {
        JsonNode body = postJson("/api/contract-review/matters", idem, bearer(OWNER),
                matter(title, contractType, stance, posture, legalDate));
        assertEquals(200, body.path("code").asInt(), body.path("message").asText());
        return body.path("data").path("matterId").asLong();
    }

    private long uploadReady(long matterId) throws Exception {
        JsonNode uploaded = upload(matterId, 1, "contract.txt", CLAUSE.getBytes(StandardCharsets.UTF_8), bearer(OWNER));
        assertEquals(200, uploaded.path("code").asInt(), uploaded.path("message").asText());
        return uploaded.path("data").path("documentId").asLong();
    }

    private int waitStage(long reviewId) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(90).toNanos();
        int stage = 0;
        while (System.nanoTime() < deadline) {
            JsonNode body = get("/api/contract-review/reviews?reviewId=" + reviewId, bearer(OWNER));
            assertEquals(200, body.path("code").asInt(), body.path("message").asText());
            stage = body.path("data").path("stage").asInt();
            if (stage >= 4) {
                return stage;
            }
            Thread.sleep(500);
        }
        return stage;
    }

    private List<String> quotes(JsonNode findings) {
        List<String> quotes = new ArrayList<>();
        for (JsonNode item : findings.path("data").path("items")) {
            String quote = item.path("evidence").path("quote").asText("");
            if (!quote.isEmpty()) {
                quotes.add(quote);
            }
        }
        return quotes;
    }

    private String matter(String title, int contractType, int stance, int posture, String legalDate) {
        String date = legalDate == null ? "" : ",\"legalAsOfDate\":\"" + legalDate + "\"";
        return "{\"title\":" + jsonString(title) + ",\"contractType\":" + contractType
                + ",\"stance\":" + stance + ",\"posture\":" + posture + date + "}";
    }

    private String jsonString(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private JsonNode postJson(String path, String idem, String authorization, String json) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        if (idem != null) {
            builder.header("Idempotency-Key", idem);
        }
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        return send(builder.build());
    }

    private JsonNode upload(long matterId, int role, String fileName, byte[] bytes, String authorization) throws Exception {
        String boundary = "----it" + System.nanoTime();
        byte[] body = multipart(boundary, matterId, role, fileName, bytes);
        HttpRequest request = HttpRequest.newBuilder(uri("/api/contract-review/matters/documents"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("Idempotency-Key", key())
                .header("Authorization", authorization)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return send(request);
    }

    private byte[] multipart(String boundary, long matterId, int role, String fileName, byte[] bytes) {
        String head = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"matterId\"\r\n\r\n" + matterId + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"role\"\r\n\r\n" + role + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n";
        String tail = "\r\n--" + boundary + "--\r\n";
        byte[] headBytes = head.getBytes(StandardCharsets.UTF_8);
        byte[] tailBytes = tail.getBytes(StandardCharsets.UTF_8);
        byte[] all = new byte[headBytes.length + bytes.length + tailBytes.length];
        System.arraycopy(headBytes, 0, all, 0, headBytes.length);
        System.arraycopy(bytes, 0, all, headBytes.length, bytes.length);
        System.arraycopy(tailBytes, 0, all, headBytes.length + bytes.length, tailBytes.length);
        return all;
    }

    private JsonNode get(String path, String authorization) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Authorization", authorization)
                .GET()
                .build();
        return send(request);
    }

    private JsonNode send(HttpRequest request) throws Exception {
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, response.statusCode());
        return mapper.readTree(response.body());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private String bearer(String accountId) {
        return bearer(accountId, AuthPrincipal.PATIENT);
    }

    private String bearer(String accountId, String role) {
        return "Bearer " + tokens.issue(accountId, "", role);
    }

    private String key() {
        return "it" + Long.toString(System.nanoTime(), 36);
    }

    private String jobError(long reviewId) {
        Integer rows = jdbc.queryForObject("SELECT COUNT(*) FROM review_job WHERE review_id = ?", Integer.class, reviewId);
        if (rows == null || rows == 0) {
            return "没有投递任务";
        }
        return jdbc.queryForObject(
                "SELECT CONCAT(status, ' ', IFNULL(last_error, '')) FROM review_job WHERE review_id = ? ORDER BY id DESC LIMIT 1",
                String.class, reviewId);
    }

    private int count(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    private String text(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }

    /** 本地示例核验，不访问外网模型。 */
    @TestConfiguration
    static class LocalVerifier {
        @Bean
        @Primary
        ClauseVerifier stackClauseVerifier() {
            return ExampleQuestionVerifier::verify;
        }
    }

    /** 挂号本地配置里的中间件地址。口令只留在内存。 */
    private static final class Registration {
        private final String contractReviewUrl;
        private final String adminUrl;
        private final String username;
        private final String password;
        private final String redisHost;
        private final String redisPort;
        private final String redisPassword;
        private final String nameServer;
        private final String xxlEnabled;
        private final String xxlAdmin;
        private final String xxlToken;

        private Registration(String contractReviewUrl, String adminUrl, String username, String password,
                             String redisHost, String redisPort, String redisPassword, String nameServer,
                             String xxlEnabled, String xxlAdmin, String xxlToken) {
            this.contractReviewUrl = contractReviewUrl;
            this.adminUrl = adminUrl;
            this.username = username;
            this.password = password;
            this.redisHost = redisHost;
            this.redisPort = redisPort;
            this.redisPassword = redisPassword;
            this.nameServer = nameServer;
            this.xxlEnabled = xxlEnabled;
            this.xxlAdmin = xxlAdmin;
            this.xxlToken = xxlToken;
        }

        static Registration load() throws Exception {
            Path file = locate();
            Map<String, Object> spring = null;
            String nameServer = null;
            Map<String, Object> xxl = null;
            for (Object document : new Yaml().loadAll(Files.readString(file))) {
                if (!(document instanceof Map<?, ?>)) {
                    continue;
                }
                Map<String, Object> root = cast(document);
                if (root.get("spring") instanceof Map<?, ?> && spring == null) {
                    spring = cast(root.get("spring"));
                }
                if (root.get("rocketmq") instanceof Map<?, ?>) {
                    Object server = cast(root.get("rocketmq")).get("name-server");
                    if (server != null) {
                        nameServer = String.valueOf(server);
                    }
                }
                if (root.get("consult") instanceof Map<?, ?>) {
                    Object section = cast(root.get("consult")).get("xxl");
                    if (section instanceof Map<?, ?> && xxl == null) {
                        xxl = cast(section);
                    }
                }
            }
            if (spring == null || nameServer == null || xxl == null) {
                throw new IllegalStateException("挂号配置里没有数据源、NameServer 或 XXL-JOB");
            }
            Map<String, Object> datasource = cast(spring.get("datasource"));
            Map<String, Object> redis = cast(cast(spring.get("data")).get("redis"));
            String url = String.valueOf(datasource.get("url"));
            Object admin = xxl.get("admin-addresses");
            if (admin == null || String.valueOf(admin).isBlank()) {
                throw new IllegalStateException("挂号配置里没有 XXL-JOB 调度中心地址");
            }
            return new Registration(swapDatabase(url, "contract_review"), swapDatabase(url, "mysql"),
                    String.valueOf(datasource.get("username")), String.valueOf(datasource.get("password")),
                    String.valueOf(redis.get("host")), String.valueOf(redis.get("port")),
                    redis.get("password") == null ? "" : String.valueOf(redis.get("password")),
                    nameServer, String.valueOf(xxl.get("enabled")), String.valueOf(admin),
                    xxl.get("access-token") == null ? "" : String.valueOf(xxl.get("access-token")));
        }

        void ensureContractReviewDatabase() throws Exception {
            try (Connection connection = DriverManager.getConnection(adminUrl, username, password);
                 Statement statement = connection.createStatement()) {
                statement.execute("CREATE DATABASE IF NOT EXISTS contract_review "
                        + "DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            }
        }

        String contractReviewUrl() {
            return contractReviewUrl;
        }

        String username() {
            return username;
        }

        String password() {
            return password;
        }

        String redisHost() {
            return redisHost;
        }

        String redisPort() {
            return redisPort;
        }

        String redisPassword() {
            return redisPassword;
        }

        String nameServer() {
            return nameServer;
        }

        String xxlEnabled() {
            return xxlEnabled;
        }

        String xxlAdmin() {
            return xxlAdmin;
        }

        String xxlToken() {
            return xxlToken;
        }

        private static Path locate() {
            List<Path> candidates = List.of(
                    Path.of("..", "..", "..", "bahealth", "registration-assistant", "config", "application-local.yml"),
                    Path.of("..", "..", "bahealth", "registration-assistant", "config", "application-local.yml"),
                    Path.of("d:/vita/bahealth/registration-assistant/config/application-local.yml"));
            for (Path candidate : candidates) {
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
            throw new IllegalStateException("找不到挂号的 application-local.yml");
        }

        private static String swapDatabase(String url, String database) {
            int scheme = url.indexOf("//");
            int slash = url.indexOf('/', scheme + 2);
            int query = url.indexOf('?', slash);
            String tail = query < 0 ? "" : url.substring(query);
            return url.substring(0, slash + 1) + database + tail;
        }

        @SuppressWarnings("unchecked")
        private static Map<String, Object> cast(Object value) {
            return (Map<String, Object>) value;
        }
    }
}
