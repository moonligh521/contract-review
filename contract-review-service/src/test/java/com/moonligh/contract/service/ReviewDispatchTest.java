package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.ReviewJobStatus;
import com.moonligh.contract.api.enums.ReviewStage;
import com.moonligh.contract.store.ContractRepository;
import com.moonligh.contract.store.InMemoryContractStore;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 投递失败会重试，超过次数后失败；同一阶段消息再执行不会重复判定。 */
class ReviewDispatchTest {

    @Test
    void sendFailureRetriesThenStops() {
        InMemoryContractStore store = new InMemoryContractStore();
        AtomicInteger sends = new AtomicInteger();
        ReviewJobPublisher publisher = new ReviewJobPublisher(store, (topic, message) -> {
            sends.incrementAndGet();
            throw new IllegalStateException("broker down");
        });
        String key = "9:4:abc";
        store.saveReviewJob(new ContractRepository.ReviewJob(
                9L, 9L, ReviewStage.JUDGED, "abc", key, ReviewJobStatus.PENDING));
        publisher.deliver(key);
        publisher.deliver(key);
        ContractRepository.ReviewJob waiting = store.findReviewJob(key);
        assertEquals(ReviewJobStatus.PENDING, waiting.status());
        assertEquals(2, waiting.attemptCount());
        assertTrue(waiting.nextAttemptAt().isAfter(LocalDateTime.now().minusSeconds(1)));
        assertEquals(0, store.findDueReviewJobs(LocalDateTime.now(), 10).size());
        publisher.deliver(key);
        assertEquals(ReviewJobStatus.FAILED, store.findReviewJob(key).status());
        assertEquals(3, sends.get());
        publisher.requeue(key);
        assertEquals(ReviewJobStatus.PENDING, store.findReviewJob(key).status());
        publisher.deliver(key);
        assertEquals(ReviewJobStatus.PENDING, store.findReviewJob(key).status());
        assertEquals(1, store.findReviewJob(key).attemptCount());
        assertEquals(4, sends.get());
    }

    @Test
    void replayDoesNotJudgeTwice() {
        InMemoryContractStore store = new InMemoryContractStore();
        AtomicInteger applied = new AtomicInteger();
        ReviewJobPublisher publisher = new ReviewJobPublisher(store, (ReviewJobPublisher.StageSender) null);
        publisher.bind(job -> applied.incrementAndGet());
        String key = "8:4:abc";
        store.saveReviewJob(new ContractRepository.ReviewJob(
                8L, 8L, ReviewStage.JUDGED, "abc", key, ReviewJobStatus.PENDING));
        publisher.deliver(key);
        publisher.deliver(key);
        assertEquals(1, applied.get());
        assertEquals(ReviewJobStatus.SENT, store.findReviewJob(key).status());
        assertEquals(ReviewJobPublisher.JUDGE_TOPIC, "contract-review-judge");
    }
}
