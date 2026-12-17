package com.moonligh.contract.service;

import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.store.ContractRepository;

import java.util.ArrayList;
import java.util.List;

/** 用字二元组余弦，从规则找条款，也从条款找规则。 */
final class EmbeddingRetriever {
    private static final int CANDIDATE_LIMIT = 8;

    private EmbeddingRetriever() {
    }

    /**
     * 一个字二元组及其出现次数。
     *
     * @param text 两个连续字符
     * @param count 出现次数
     */
    private record Gram(String text, int count) {
    }

    /**
     * 条款和它与规则文本的余弦。
     *
     * @param clause 条款
     * @param score 余弦，0 到 1
     */
    private record Scored(ContractRepository.Clause clause, double score) {
    }

    /**
     * 合并双向候选，最多八条。
     *
     * @param check 检查定义
     * @param clauses 当前文档条款
     * @return 嵌入候选，没有时为空列表
     */
    static List<ContractRepository.Clause> candidates(CheckDefinitionDto check,
                                                      List<ContractRepository.Clause> clauses) {
        List<Gram> ruleGrams = grams(ruleText(check));
        List<Scored> fromRule = new ArrayList<>();
        for (ContractRepository.Clause clause : clauses) {
            // 规则文本和条款没有共同二元组时，不从规则侧收录。
            double score = cosine(ruleGrams, grams(clause.text()));
            if (score > 0) {
                fromRule.add(new Scored(clause, score));
            }
        }
        fromRule.sort((left, right) -> Double.compare(right.score(), left.score()));
        List<ContractRepository.Clause> merged = new ArrayList<>();
        for (Scored scored : fromRule) {
            // 条款侧只有当前这一条规则。余弦大于 0 时，该规则就是它最近的规则。
            if (merged.size() == CANDIDATE_LIMIT) {
                break;
            }
            merged.add(scored.clause());
        }
        return merged;
    }

    /**
     * 规则侧文本用核验问题和首选文本，不用提示词本身。
     *
     * @param check 检查定义
     * @return 拼接后的规则文本
     */
    private static String ruleText(CheckDefinitionDto check) {
        String question = check.getVerifyQuestion() == null ? "" : check.getVerifyQuestion();
        String preferred = check.getPreferredText() == null ? "" : check.getPreferredText();
        return question + preferred;
    }

    /**
     * 按字符顺序切出二元组并合并相同项。
     *
     * @param text 原文
     * @return 按文本排序的二元组，不足两个字符时为空列表
     */
    private static List<Gram> grams(String text) {
        if (text.length() < 2) {
            return List.of();
        }
        List<String> raw = new ArrayList<>();
        for (int index = 0; index < text.length() - 1; index++) {
            raw.add(text.substring(index, index + 2));
        }
        raw.sort(String::compareTo);
        List<Gram> grams = new ArrayList<>();
        String current = raw.get(0);
        int count = 1;
        for (int index = 1; index < raw.size(); index++) {
            if (raw.get(index).equals(current)) {
                count++;
            } else {
                grams.add(new Gram(current, count));
                current = raw.get(index);
                count = 1;
            }
        }
        grams.add(new Gram(current, count));
        return grams;
    }

    /**
     * 两组二元组的余弦。没有共同项时为 0。
     *
     * @param left 左侧计数
     * @param right 右侧计数
     * @return 余弦
     */
    private static double cosine(List<Gram> left, List<Gram> right) {
        if (left.isEmpty() || right.isEmpty()) {
            return 0;
        }
        double dot = 0;
        int leftIndex = 0;
        int rightIndex = 0;
        while (leftIndex < left.size() && rightIndex < right.size()) {
            int compared = left.get(leftIndex).text().compareTo(right.get(rightIndex).text());
            if (compared == 0) {
                dot += (double) left.get(leftIndex).count() * right.get(rightIndex).count();
                leftIndex++;
                rightIndex++;
            } else if (compared < 0) {
                leftIndex++;
            } else {
                rightIndex++;
            }
        }
        if (dot <= 0) {
            return 0;
        }
        return dot / (norm(left) * norm(right));
    }

    /**
     * 计数向量的长度。
     *
     * @param grams 二元组计数
     * @return 欧氏长度
     */
    private static double norm(List<Gram> grams) {
        double sum = 0;
        for (Gram gram : grams) {
            sum += (double) gram.count() * gram.count();
        }
        return Math.sqrt(sum);
    }
}
