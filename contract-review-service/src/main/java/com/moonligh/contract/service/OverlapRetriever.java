package com.moonligh.contract.service;

import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.store.ContractRepository;

import java.util.ArrayList;
import java.util.List;

/** 用检查项提示词做条款子串召回。 */
final class OverlapRetriever {
    private static final int CANDIDATE_LIMIT = 8;

    private OverlapRetriever() {
    }

    /**
     * 按提示词收录条款，最多八条。
     *
     * @param check 检查定义
     * @param clauses 当前文档条款
     * @return 词面候选，没有时为空列表
     */
    static List<ContractRepository.Clause> candidates(CheckDefinitionDto check,
                                                      List<ContractRepository.Clause> clauses) {
        List<String> hints = check.getHints() == null ? List.of() : check.getHints();
        List<ContractRepository.Clause> matched = new ArrayList<>();
        for (ContractRepository.Clause clause : clauses) {
            // 提示词有一段出现在条款里，就收进候选。
            if (hints.stream().anyMatch(hint -> clause.text().contains(hint))) {
                matched.add(clause);
                // 达到上限后不再继续，避免一次验证过多条款。
                if (matched.size() == CANDIDATE_LIMIT) {
                    break;
                }
            }
        }
        return matched;
    }
}
