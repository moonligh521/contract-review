package com.moonligh.contract.service;

import com.moonligh.contract.store.ContractRepository;

import java.util.List;

/** 嵌入候选盖住全部词面候选时才改用嵌入。 */
final class RecallGate {
    private RecallGate() {
    }

    /**
     * 比较两边候选并决定这次用哪一边。
     *
     * @param overlap 词面候选
     * @param embedding 嵌入候选
     * @return 选用的候选
     */
    static List<ContractRepository.Clause> choose(List<ContractRepository.Clause> overlap,
                                                  List<ContractRepository.Clause> embedding) {
        // 词面命中有一条不在嵌入里，就继续用词面，避免漏掉已经能召回的条款。
        if (covers(embedding, overlap)) {
            return embedding;
        }
        return overlap;
    }

    /**
     * 嵌入是否包含每一条词面候选。
     *
     * @param embedding 嵌入候选
     * @param overlap 词面候选
     * @return 全部包含时为 true
     */
    private static boolean covers(List<ContractRepository.Clause> embedding,
                                  List<ContractRepository.Clause> overlap) {
        for (ContractRepository.Clause required : overlap) {
            boolean found = false;
            for (ContractRepository.Clause candidate : embedding) {
                if (candidate.id() == required.id()) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }
}
