package com.moonligh.contract.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.model.ModelReply;
import com.moonligh.consult.framework.model.ModelStatus;
import com.moonligh.contract.api.enums.ModelRelation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** 网关返回的正文要能对上条款；失败和无法核验都得到空结论。 */
class FallbackModelTest {

    @Test
    void quoteMustBeASliceOfTheClause() {
        FallbackModelVerifier verifier = verifier(
                "{\"relation\":\"VIOLATES\",\"quote\":\"九十日\"}");
        ExampleQuestionVerifier.Verdict verdict = verifier.verify("payment", "付款期限", "付款期限为九十日。");
        assertEquals(ModelRelation.VIOLATES, verdict.relation());
        assertEquals("九十日", verdict.quote());
        assertEquals("付款期限为九十日。".indexOf("九十日"), verdict.start());

        FallbackModelVerifier unrelated = verifier(
                "{\"relation\":\"NOT_THIS_CLAUSE\",\"quote\":\"\"}");
        ExampleQuestionVerifier.Verdict absent = unrelated.verify("payment", "付款期限", "付款期限为九十日。");
        assertEquals(ModelRelation.NOT_THIS_CLAUSE, absent.relation());
        assertEquals("", absent.quote());
    }

    @Test
    void quoteOutsideTheClauseIsUnverifiable() {
        FallbackModelVerifier verifier = verifier(
                "{\"relation\":\"VIOLATES\",\"quote\":\"不在条款里\"}");
        assertNull(verifier.verify("payment", "付款期限", "付款期限为九十日。"));
    }

    @Test
    void gatewayFailureReturnsNullInsteadOfThrowing() {
        FallbackModelVerifier verifier = new FallbackModelVerifier(new ObjectMapper(),
                (primary, fallback, system, user, timeoutMs, maxConcurrency, acquireWaitMs) ->
                        ModelReply.failed(ModelStatus.UNAVAILABLE, 1, "deepseek-v4.1pro"));
        assertDoesNotThrow(() -> assertNull(verifier.verify("payment", "付款期限", "付款期限为九十日。")));
    }

    @Test
    void unreadableOutputReturnsNull() {
        assertNull(verifier("不是 JSON").verify("payment", "付款期限", "付款期限为九十日。"));
    }

    private static FallbackModelVerifier verifier(String content) {
        return new FallbackModelVerifier(new ObjectMapper(),
                (primary, fallback, system, user, timeoutMs, maxConcurrency, acquireWaitMs) ->
                        new ModelReply(ModelStatus.SUCCESS, content, 1, "qwen4-max", false));
    }
}
