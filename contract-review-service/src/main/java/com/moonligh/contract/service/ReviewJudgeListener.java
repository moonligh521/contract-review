package com.moonligh.contract.service;

import com.moonligh.consult.framework.mq.ConsultMqSender;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;

/**
 * 消费判定主题。重复消息由审查服务按阶段和输入哈希跳过。
 */
@Component
@ConditionalOnBean(ConsultMqSender.class)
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
