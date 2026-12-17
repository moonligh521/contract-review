package com.moonligh.contract.service;

/** 检索后再验证。测试可以换一份假结论。 */
@FunctionalInterface
interface ClauseVerifier {

    /**
     * 对一条条款给出关系、区间和引用。
     *
     * @param checkCode 检查编码
     * @param question 检索问题。本地核验可以不用
     * @param clause 条款原文
     * @return 结论。主模型重试后仍失败、兜底也失败时为空
     */
    ExampleQuestionVerifier.Verdict verify(String checkCode, String question, String clause);
}
