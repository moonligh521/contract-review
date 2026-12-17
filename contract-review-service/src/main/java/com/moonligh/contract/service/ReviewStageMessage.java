package com.moonligh.contract.service;

/**
 * 队列消息。只带审查标识、阶段和输入哈希，不带合同正文。
 *
 * @param reviewId 审查
 * @param stage 阶段数字编码
 * @param inputSha256 输入哈希
 * @param messageKey 幂等键
 */
public record ReviewStageMessage(long reviewId, int stage, String inputSha256, String messageKey) {
}
