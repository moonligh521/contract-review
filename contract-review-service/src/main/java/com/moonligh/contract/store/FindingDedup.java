package com.moonligh.contract.store;

import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.review.EvidenceDto;
import com.moonligh.contract.api.review.FindingItem;

/**
 * 发现去重键。有条款时含区间，没有条款时含最终状态。
 */
public final class FindingDedup {
    private FindingDedup() {
    }

    /**
     * 同一审查内相同键只保留一条。
     *
     * @param finding 发现
     * @return 64 位十六进制
     */
    public static String key(FindingItem finding) {
        String code = finding.getCheckCode() == null ? "" : finding.getCheckCode();
        // 没有条款时按规则、最终状态和缺失标记区分，避免不同结论撞成一行。
        if (finding.getClauseId() == null) {
            String status = finding.getStatus() == null ? "" : finding.getStatus().name();
            return Digests.sha256Hex(code + "\0" + status + "\0ABSENCE");
        }
        int start = 0;
        int end = 0;
        EvidenceDto evidence = finding.getEvidence();
        if (evidence != null) {
            if (evidence.getCharStart() != null) {
                start = evidence.getCharStart();
            }
            if (evidence.getCharEnd() != null) {
                end = evidence.getCharEnd();
            }
        }
        return Digests.sha256Hex(code + "\0" + finding.getClauseId() + "\0" + start + "\0" + end);
    }
}
