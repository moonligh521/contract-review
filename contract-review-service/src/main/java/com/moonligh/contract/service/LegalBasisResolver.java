package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;

import java.time.LocalDate;
import java.util.List;

/**
 * 按行为日期选择已发布且已核验的法条快照。发现的事实日期优先，否则用事项日期。
 */
final class LegalBasisResolver {
    private LegalBasisResolver() {
    }

    /**
     * 发现上的事实日期优先。没有时用事项的法律适用日。两边都没有表示事实不足。
     *
     * @param factDate 发现的事实日期，可空
     * @param matterDate 事项的法律适用日，可空
     * @return 用来选版本的日期。无法确定时为空
     */
    static LocalDate behaviorDate(LocalDate factDate, LocalDate matterDate) {
        return factDate != null ? factDate : matterDate;
    }

    /**
     * 选出不晚于行为日期、且尚未失效的最新一版。
     *
     * @param snapshots 已保存的快照
     * @param articleNumber 条号
     * @param asOf 行为日期。为空表示事实不足
     * @return 适用快照。没有可用版本时为空
     */
    static LegalBasisSnapshotDetail applicable(List<LegalBasisSnapshotDetail> snapshots, String articleNumber,
                                               LocalDate asOf) {
        if (articleNumber == null || asOf == null || snapshots == null) {
            return null;
        }
        LegalBasisSnapshotDetail chosen = null;
        for (LegalBasisSnapshotDetail snapshot : snapshots) {
            if (!covers(snapshot, articleNumber, asOf)) {
                continue;
            }
            if (chosen == null || newer(snapshot, chosen)) {
                chosen = snapshot;
            }
        }
        return chosen;
    }

    /** 已发布、已核验，并且行为日期落在施行和失效之间。 */
    private static boolean covers(LegalBasisSnapshotDetail snapshot, String articleNumber, LocalDate asOf) {
        if (snapshot.getStatus() != LegalBasisSnapshotStatus.PUBLISHED
                || snapshot.getSourceVerification() != SourceVerification.VERIFIED
                || !articleNumber.equals(snapshot.getArticleNumber())) {
            return false;
        }
        if (snapshot.getEffectiveDate() != null && asOf.isBefore(snapshot.getEffectiveDate())) {
            return false;
        }
        return snapshot.getExpiryDate() == null || asOf.isBefore(snapshot.getExpiryDate());
    }

    /** 施行日更晚的一版优先。没有施行日的不覆盖已有选择。 */
    private static boolean newer(LegalBasisSnapshotDetail candidate, LegalBasisSnapshotDetail current) {
        if (candidate.getEffectiveDate() == null) {
            return false;
        }
        if (current.getEffectiveDate() == null) {
            return true;
        }
        return candidate.getEffectiveDate().isAfter(current.getEffectiveDate());
    }
}
