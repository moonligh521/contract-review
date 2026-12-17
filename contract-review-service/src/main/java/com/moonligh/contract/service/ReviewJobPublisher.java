package com.moonligh.contract.service;

import com.moonligh.consult.framework.mq.ConsultMqSender;
import com.moonligh.contract.api.enums.ReviewJobStatus;
import com.moonligh.contract.api.enums.ReviewStage;
import com.moonligh.contract.store.ContractRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.function.Consumer;

/**
 * 按 Outbox 投递审查阶段。有消息发送器时走 RocketMQ，否则在进程内执行。
 */
@Component
public class ReviewJobPublisher {
    /** 同一条任务最多投递三次，含第一次。 */
    static final int MAX_ATTEMPTS = 3;
    /** 判定主题。 */
    static final String JUDGE_TOPIC = "contract-review-judge";
    /** 修订主题。 */
    static final String REVISE_TOPIC = "contract-review-revise";
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final int BATCH = 100;

    private final ContractRepository store;
    private final StageSender sender;
    /** 到期清空。测试构造不传。 */
    private final DocumentRetention retention;
    private Consumer<ContractRepository.ReviewJob> handler = job -> {
    };

    /**
     * 生产构造。没有发送器时不连队列。
     *
     * @param store 存储
     * @param senders 平台消息发送器，没有时为空
     * @param retention 到期清空。天数为 0 时不删除
     */
    @Autowired
    public ReviewJobPublisher(ContractRepository store, ObjectProvider<ConsultMqSender> senders,
                              DocumentRetention retention) {
        this(store, adapt(senders.getIfAvailable()), retention);
    }

    /**
     * 指定发送器。测试传入空表示进程内执行。
     *
     * @param store 存储
     * @param sender 发送器，可空
     */
    ReviewJobPublisher(ContractRepository store, StageSender sender) {
        this(store, sender, null);
    }

    private ReviewJobPublisher(ContractRepository store, StageSender sender, DocumentRetention retention) {
        this.store = store;
        this.sender = sender;
        this.retention = retention;
    }

    /** 平台发送器转成阶段发送。没有平台发送器时为空。 */
    private static StageSender adapt(ConsultMqSender sender) {
        if (sender == null) {
            return null;
        }
        return (topic, message) -> sender.syncSendJson(topic, message);
    }

    /**
     * 进程内执行时由审查服务接手。
     *
     * @param handler 阶段执行
     */
    void bind(Consumer<ContractRepository.ReviewJob> handler) {
        this.handler = handler == null ? job -> {
        } : handler;
    }

    /** 是否把消息交给队列，而不是当前进程。 */
    boolean usesQueue() {
        return sender != null;
    }

    /** 扫描到点的待投递任务。没有队列时不扫描。 */
    @Scheduled(fixedDelay = 1000)
    public void publishDue() {
        // 没有队列时也清到期正文。领取逻辑仍只在有队列时跑。
        if (retention != null) {
            retention.purge(LocalDateTime.now(ZONE));
        }
        if (sender == null) {
            return;
        }
        for (ContractRepository.ReviewJob job : store.findDueReviewJobs(LocalDateTime.now(ZONE), BATCH)) {
            deliver(job.messageKey());
        }
    }

    /**
     * 把失败任务重新放回待投递。
     *
     * @param messageKey 消息键
     */
    void requeue(String messageKey) {
        ContractRepository.ReviewJob job = store.findReviewJob(messageKey);
        if (job == null || job.status() == ReviewJobStatus.PENDING) {
            return;
        }
        store.recordReviewJobAttempt(messageKey, job.status(), ReviewJobStatus.PENDING, 0,
                LocalDateTime.now(ZONE), null);
    }

    /**
     * 领取并投递一条任务。已投递或已失败则不动。
     *
     * @param messageKey 消息键
     */
    void deliver(String messageKey) {
        ContractRepository.ReviewJob job = store.findReviewJob(messageKey);
        if (job == null || job.status() == ReviewJobStatus.SENT || job.status() == ReviewJobStatus.FAILED) {
            return;
        }
        if (job.status() == ReviewJobStatus.PENDING
                && !store.updateReviewJobStatus(messageKey, ReviewJobStatus.PENDING, ReviewJobStatus.SENDING)) {
            return;
        }
        try {
            if (sender != null) {
                String topic = job.stage() == ReviewStage.REVISED ? REVISE_TOPIC : JUDGE_TOPIC;
                sender.send(topic, new ReviewStageMessage(
                        job.reviewId(), job.stage().getCode(), job.inputSha256(), job.messageKey()));
            } else {
                handler.accept(job);
            }
            store.updateReviewJobStatus(messageKey, ReviewJobStatus.SENDING, ReviewJobStatus.SENT);
        } catch (RuntimeException ex) {
            int attempt = job.attemptCount() + 1;
            ReviewJobStatus status = attempt >= MAX_ATTEMPTS ? ReviewJobStatus.FAILED : ReviewJobStatus.PENDING;
            String error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            if (error.length() > 1000) {
                error = error.substring(0, 1000);
            }
            store.recordReviewJobAttempt(messageKey, ReviewJobStatus.SENDING, status, attempt,
                    LocalDateTime.now(ZONE).plusSeconds(attempt), error);
        }
    }

    /** 把一条阶段消息交给队列。 */
    @FunctionalInterface
    interface StageSender {
        /**
         * 发送。失败时抛出运行时异常。
         *
         * @param topic 主题
         * @param message 不含合同正文的消息
         */
        void send(String topic, ReviewStageMessage message);
    }
}
