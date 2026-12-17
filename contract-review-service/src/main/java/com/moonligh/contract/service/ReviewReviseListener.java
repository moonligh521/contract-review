package com.moonligh.contract.service;

import com.moonligh.consult.framework.mq.ConsultMqSender;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;

/**
 * 消费修订主题。阶段已经走过时不再生成修订。
 */
@Component
@ConditionalOnBean(ConsultMqSender.class)
@RocketMQMessageListener(topic = ReviewJobPublisher.REVISE_TOPIC, consumerGroup = "contract-review-revise")
public class ReviewReviseListener implements RocketMQListener<ReviewStageMessage> {
    private final ReviewService reviews;

    /**
     * @param reviews 审查服务
     */
    public ReviewReviseListener(ReviewService reviews) {
        this.reviews = reviews;
    }

    /** 处理一条修订消息。 */
    @Override
    public void onMessage(ReviewStageMessage message) {
        reviews.applyStage(message);
    }
}