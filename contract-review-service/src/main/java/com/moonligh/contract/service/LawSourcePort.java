package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;

/**
 * 对外源快照核验来源地址、版本和施行日。没有外源地址时不额外拦截。
 */
final class LawSourcePort {
    private LawSourcePort() {
    }

    /**
     * 带了来源地址的快照必须同时有版本和施行日，并且来源已核验。
     *
     * @param snapshot 已按日期选出的快照
     * @return 可以继续作为已核依据
     */
    static boolean accepts(LegalBasisSnapshotDetail snapshot) {
        if (snapshot == null) {
            return false;
        }
        if (snapshot.getSourceUrl() == null || snapshot.getSourceUrl().isBlank()) {
            return true;
        }
        return snapshot.getSourceVerification() == SourceVerification.VERIFIED
                && snapshot.getEffectiveDate() != null
                && snapshot.getVersionNo() != null
                && !snapshot.getVersionNo().isBlank();
    }
}
