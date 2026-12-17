package com.moonligh.contract.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.model.ModelEndpoint;
import com.moonligh.consult.framework.model.ModelGateway;
import com.moonligh.consult.framework.model.ModelProperties;
import com.moonligh.consult.framework.model.ModelReply;
import com.moonligh.consult.framework.model.ModelStatus;
import com.moonligh.contract.api.enums.ModelRelation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 生产检索的模型核验。调用、重试和兜底在模型网关，这里只确认引用是条款原文的切片。
 */
@Component
final class FallbackModelVerifier implements ClauseVerifier {
    private static final Logger log = LoggerFactory.getLogger(FallbackModelVerifier.class);
    private static final String SYSTEM = "只输出一个 JSON 对象，不要解释。"
            + "字段 relation 只能是 MEETS、VIOLATES、NOT_THIS_CLAUSE。"
            + "quote 必须是条款原文的连续切片，charStart 和 charEnd 对应该切片。"
            + "条款不涉及该问题时 relation 为 NOT_THIS_CLAUSE，quote 为空字符串。";

    /** 主模型地址、名称和密钥。 */
    private final ModelEndpoint primary;
    /** 兜底模型地址、名称和密钥。 */
    private final ModelEndpoint fallback;
    /** 单次调用超时。 */
    private final int timeoutMs;
    /** 每一家同时在途的上限。 */
    private final int maxConcurrency;
    /** 舱壁已满时最多再等的毫秒。 */
    private final int acquireWaitMs;
    /** 解析模型 JSON。 */
    private final ObjectMapper mapper;
    /** 带兜底的一次完成。生产走网关，测试注入固定结果。 */
    private final ModelCompletion completion;

    /**
     * 生产构造。密钥来自配置，不写入日志。
     *
     * @param gateway 模型网关
     * @param properties 主模型地址、名称和密钥
     * @param fallbackKey 通义密钥
     * @param fallbackBase 通义兼容接口地址
     * @param fallbackModel 通义模型名
     * @param timeoutMs 单次调用超时
     * @param maxConcurrency 每一家同时在途的上限
     * @param acquireWaitMs 舱壁已满时最多再等的毫秒
     * @param mapper 解析模型 JSON
     */
    @Autowired
    FallbackModelVerifier(ModelGateway gateway,
                          ModelProperties properties,
                          @Value("${model.fallback-api-key:}") String fallbackKey,
                          @Value("${model.fallback-base-url:https://maas.qianwenaiapi.com/compatible-mode/v1}") String fallbackBase,
                          @Value("${model.fallback-model-name:qwen4-max}") String fallbackModel,
                          @Value("${model.judge.timeout-ms:30000}") int timeoutMs,
                          @Value("${model.judge.max-concurrency:32}") int maxConcurrency,
                          @Value("${model.judge.acquire-wait-ms:800}") int acquireWaitMs,
                          ObjectMapper mapper) {
        this(new ModelEndpoint(properties.getModelName(), properties.getBaseUrl(), properties.getApiKey()),
                new ModelEndpoint(fallbackModel, fallbackBase, fallbackKey),
                timeoutMs, maxConcurrency, acquireWaitMs, mapper, gateway::complete);
    }

    /**
     * 测试注入一次完成结果。不访问外网。
     *
     * @param mapper 解析模型 JSON
     * @param completion 假完成
     */
    FallbackModelVerifier(ObjectMapper mapper, ModelCompletion completion) {
        this(new ModelEndpoint("deepseek-v4.1pro", "https://api.deepseek.com", "test"),
                new ModelEndpoint("qwen4-max", "https://maas.qianwenaiapi.com/compatible-mode/v1", "test"),
                1_000, 8, 50, mapper, completion);
    }

    private FallbackModelVerifier(ModelEndpoint primary, ModelEndpoint fallback, int timeoutMs, int maxConcurrency,
                                  int acquireWaitMs, ObjectMapper mapper, ModelCompletion completion) {
        this.primary = primary;
        this.fallback = fallback;
        this.timeoutMs = timeoutMs;
        this.maxConcurrency = maxConcurrency;
        this.acquireWaitMs = acquireWaitMs;
        this.mapper = mapper;
        this.completion = completion;
    }

    /**
     * 把问题和条款交给网关。网关失败或引用对不上条款时返回空结论，不把异常抛给审查。
     */
    @Override
    public ExampleQuestionVerifier.Verdict verify(String checkCode, String question, String clause) {
        String user = "问题：" + (question == null ? "" : question) + "\n条款：" + (clause == null ? "" : clause);
        try {
            // 调用、重试和换模型都在网关里。
            ModelReply reply = completion.complete(primary, fallback, SYSTEM, user, timeoutMs, maxConcurrency,
                    acquireWaitMs);
            // 没有可用正文时，审查按模型不可用处理。
            if (reply == null || reply.status() != ModelStatus.SUCCESS) {
                log.warn("model unverified status={}", reply == null ? "empty" : reply.status());
                return null;
            }
            // 引用对不上条款，这次核验作废。
            ExampleQuestionVerifier.Verdict verdict = parse(reply.content(), clause);
            if (verdict == null) {
                log.warn("model output unverifiable model={}", reply.modelName());
            }
            return verdict;
        } catch (RuntimeException ex) {
            // 异常留在适配器里，不抛给审查。
            log.warn("model call failed type={}", ex.getClass().getSimpleName(), ex);
            return null;
        }
    }

    /** 引用必须是条款切片。对不上就当这次没核验成。 */
    private ExampleQuestionVerifier.Verdict parse(String content, String clause) {
        if (content == null || content.isBlank() || clause == null) {
            return null;
        }
        // 允许模型在 JSON 前后夹一句说明，只取对象本身。
        String json = content.trim();
        int fence = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (fence < 0 || end <= fence) {
            return null;
        }
        try {
            JsonNode node = mapper.readTree(json.substring(fence, end + 1));
            ModelRelation relation = relationOf(node.path("relation").asText(""));
            if (relation == null) {
                return null;
            }
            // 条款不涉及该问题时，允许空引用。
            if (relation == ModelRelation.NOT_THIS_CLAUSE) {
                return new ExampleQuestionVerifier.Verdict(relation, 0, 0, "");
            }
            // 引用必须是条款里的连续切片，位置按原文重算。
            String quote = node.path("quote").asText("");
            int start = clause.indexOf(quote);
            if (quote.isEmpty() || start < 0) {
                return null;
            }
            return new ExampleQuestionVerifier.Verdict(relation, start, start + quote.length(), quote);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private static ModelRelation relationOf(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String name = raw.trim();
        for (ModelRelation relation : ModelRelation.values()) {
            if (relation.name().equals(name)) {
                return relation;
            }
        }
        return null;
    }

    /** 网关的一次带兜底完成。测试用它替掉真实 HTTP。 */
    @FunctionalInterface
    interface ModelCompletion {
        /**
         * @param primary 主模型
         * @param fallback 兜底模型
         * @param system 系统提示
         * @param user 问题和条款
         * @param timeoutMs 单次超时
         * @param maxConcurrency 舱壁上限
         * @param acquireWaitMs 舱壁等待
         * @return 成功正文或失败状态
         */
        ModelReply complete(ModelEndpoint primary, ModelEndpoint fallback, String system, String user,
                            int timeoutMs, int maxConcurrency, int acquireWaitMs);
    }
}
