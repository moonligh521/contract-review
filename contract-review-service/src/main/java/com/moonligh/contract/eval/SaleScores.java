package com.moonligh.contract.eval;

import java.util.List;

/**
 * 黄金集的六项确定性分数。不用模型当裁判。
 */
public final class SaleScores {
    private SaleScores() {
    }

    /**
     * 实际检查顺序与配置一致则为 1。
     *
     * @param expected 配置顺序
     * @param actual 实际顺序
     * @return 0 或 1
     */
    public static int profileExact(List<String> expected, List<String> actual) {
        return expected.equals(actual) ? 1 : 0;
    }

    /**
     * 应执行的红线检查里，实际执行到的比例。
     *
     * @param expectedRedLines 配置选中的红线检查
     * @param executed 实际执行的检查
     * @return 0 到 1
     */
    public static double redlineCheckCoverage(List<String> expectedRedLines, List<String> executed) {
        if (expectedRedLines.isEmpty()) {
            return 1.0d;
        }
        int hit = 0;
        for (String code : expectedRedLines) {
            if (executed.contains(code)) {
                hit++;
            }
        }
        return (double) hit / expectedRedLines.size();
    }

    /**
     * 已执行红线事实的召回。分母为 0 时记 1。
     *
     * @param truePositive 命中的红线事实
     * @param falseNegative 漏掉的红线事实
     * @return 召回率
     */
    public static double redlineRecall(int truePositive, int falseNegative) {
        int denominator = truePositive + falseNegative;
        if (denominator == 0) {
            return 1.0d;
        }
        return (double) truePositive / denominator;
    }

    /**
     * 每条引用都是规范文本的子串则为 1。空引用不算通过。
     *
     * @param quotes 对外引用
     * @param canonical 规范文本
     * @return 0 或 1
     */
    public static int evidenceOk(List<String> quotes, String canonical) {
        for (String quote : quotes) {
            if (quote == null || quote.isEmpty() || !canonical.contains(quote)) {
                return 0;
            }
        }
        return 1;
    }

    /**
     * 每条缺失都有完整覆盖记录则为 1。
     *
     * @param notFoundCount 缺失条数
     * @param coveredNotFound 带覆盖执行标识的缺失条数
     * @return 0 或 1
     */
    public static int absenceValid(int notFoundCount, int coveredNotFound) {
        return notFoundCount == coveredNotFound ? 1 : 0;
    }

    /**
     * 每条法律合规风险都有已核验的直接依据则为 1。没有这类风险时为 1。
     *
     * @param legalRiskCount 法律合规风险条数
     * @param withDirectBasis 已挂直接依据的条数
     * @return 0 或 1
     */
    public static int legalBasisValid(int legalRiskCount, int withDirectBasis) {
        return legalRiskCount == withDirectBasis ? 1 : 0;
    }

    /**
     * 全部真实发现的召回。分母为 0 时记 1。
     *
     * @param truePositive 命中的发现
     * @param falseNegative 漏掉的发现
     * @return 召回率
     */
    public static double multiFindingRecall(int truePositive, int falseNegative) {
        return redlineRecall(truePositive, falseNegative);
    }

    /**
     * 每条修订都能对上原文区间、动作，且没有区间冲突，则为 1。没有修订时为 1。
     *
     * @param located 定位正确的修订数
     * @param total 修订总数
     * @return 0 或 1
     */
    public static int revisionLocationAccuracy(int located, int total) {
        if (total == 0) {
            return 1;
        }
        return located == total ? 1 : 0;
    }
}
