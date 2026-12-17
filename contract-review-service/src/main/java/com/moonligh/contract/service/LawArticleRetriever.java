package com.moonligh.contract.service;

import com.moonligh.contract.api.enums.LegalBasisSnapshotStatus;
import com.moonligh.contract.api.enums.SourceVerification;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;

import java.util.ArrayList;
import java.util.List;

/** 从已入库法条快照召回候选。一期只做本机词面，不访问嵌入模型。 */
final class LawArticleRetriever {
    private LawArticleRetriever() {
    }

    /**
     * 召回已发布且已核验、原文非空的快照。
     *
     * @param documentName 检查项上的法名，可空
     * @param articleNumber 检查项上的条号。空表示按原文重叠召回
     * @param clauseText 当前条款原文
     * @param snapshots 已保存的快照
     * @return 候选快照。没有命中时为空列表
     */
    static List<LegalBasisSnapshotDetail> retrieve(String documentName, String articleNumber, String clauseText,
                                                   List<LegalBasisSnapshotDetail> snapshots) {
        List<LegalBasisSnapshotDetail> hits = new ArrayList<>();
        if (snapshots == null) {
            return hits;
        }
        // 写了条号时只留同条号。没写条号时要求法名一致且条款包含快照原文。
        for (LegalBasisSnapshotDetail snapshot : snapshots) {
            if (!published(snapshot)) {
                continue;
            }
            if (articleNumber != null && !articleNumber.isBlank()) {
                if (articleNumber.equals(snapshot.getArticleNumber())) {
                    hits.add(snapshot);
                }
                continue;
            }
            if (overlaps(documentName, clauseText, snapshot)) {
                hits.add(snapshot);
            }
        }
        return hits;
    }

    /** 已发布、已核验，并且有原文。 */
    private static boolean published(LegalBasisSnapshotDetail snapshot) {
        return snapshot.getStatus() == LegalBasisSnapshotStatus.PUBLISHED
                && snapshot.getSourceVerification() == SourceVerification.VERIFIED
                && snapshot.getOriginalText() != null
                && !snapshot.getOriginalText().isBlank();
    }

    /** 法名都写了时必须相同，并且条款原文包含快照原文。 */
    private static boolean overlaps(String documentName, String clauseText, LegalBasisSnapshotDetail snapshot) {
        if (documentName != null && !documentName.isBlank()
                && snapshot.getDocumentName() != null && !snapshot.getDocumentName().isBlank()
                && !documentName.equals(snapshot.getDocumentName())) {
            return false;
        }
        if (clauseText == null || clauseText.isBlank()) {
            return false;
        }
        return clauseText.contains(snapshot.getOriginalText());
    }
}
