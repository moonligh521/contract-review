package com.moonligh.contract.service;

import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 消费判定主题。重复消息由审查服务按阶段和输入哈希跳过。
 * 按 NameServer 是否写出来决定要不要听，不靠自动配置里的发送器是否已经出现。
 */
@Component
@ConditionalOnProperty(name = "rocketmq.name-server")
@RocketMQMessageListener(topic = ReviewJobPublisher.JUDGE_TOPIC, consumerGroup = "contract-review-judge")
public class ReviewJudgeListener implements RocketMQListener<ReviewStageMessage> {
    private final ReviewService reviews;

    /**
     * @param reviews 审查服务
     */
    public ReviewJudgeListener(ReviewService reviews) {
        this.reviews = reviews;
    }

    /** 处理一条判定消息。 */
    @Override
    public void onMessage(ReviewStageMessage message) {
        reviews.applyStage(message);
    }
}
