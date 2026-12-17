package com.moonligh.contract.store;

import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.ReviewJobStatus;
import com.moonligh.contract.api.enums.ReviewStage;
import com.moonligh.contract.api.enums.EntitySource;
import com.moonligh.contract.api.enums.EntityType;
import com.moonligh.contract.api.enums.EntityValueType;
import com.moonligh.contract.api.enums.LiabilityCapBasis;
import com.moonligh.contract.api.enums.PartySide;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.export.ExportDetail;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.playbook.PlaybookDetail;
import com.moonligh.contract.api.revision.RevisionItem;
import com.moonligh.contract.api.review.CheckSummary;
import com.moonligh.contract.api.review.CoverageItem;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.api.signoff.SignOffResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface ContractRepository {
    long nextId();

    MatterDetail findMatter(long matterId);
    void saveMatter(MatterDetail matter);
    int countDocuments(long matterId);

    /**
     * 列出事项下的文档主键。
     *
     * @param matterId 事项
     * @return 文档主键，没有时为空列表
     */
    List<Long> findDocumentIds(long matterId);

    /**
     * 记录创建人对另一账号的读取授权。重复授予不新增第二行。
     *
     * @param matterId 事项
     * @param accountId 被授权账号
     * @param actorId 创建人
     */
    void saveGrant(long matterId, String accountId, String actorId);

    /**
     * 该账号是否已被授权读取事项。
     *
     * @param matterId 事项
     * @param accountId 账号
     * @return 已授权时为 true
     */
    boolean isGranted(long matterId, String accountId);

    int countReviews(long matterId);

    StoredDocument findDocument(long documentId);

    /**
     * 只读原始文件字节。
     *
     * @param documentId 文档
     * @return 没有文档时为空数组
     */
    byte[] findOriginalBytes(long documentId);
    void saveDocument(StoredDocument document);
    void saveClause(Clause clause);
    Clause findClause(long clauseId);
    void saveCell(Cell cell);
    List<Cell> findCells(long documentId);
    void updateCellStatus(long cellId, EntityCellStatus status);
    void saveReviewStep(ReviewStep step);
    List<ReviewStep> findReviewSteps(long reviewId);
    void saveReviewJob(ReviewJob job);
    ReviewJob findReviewJob(String messageKey);
    boolean updateReviewJobStatus(String messageKey, ReviewJobStatus expected, ReviewJobStatus status);

    /**
     * 取出到点的待投递任务。
     *
     * @param now 当前时间
     * @param limit 本批上限
     * @return 待投递任务，没有时为空列表
     */
    List<ReviewJob> findDueReviewJobs(LocalDateTime now, int limit);

    /**
     * 在期望状态上记下一次投递结果。
     *
     * @param messageKey 消息键
     * @param expected 期望的当前状态
     * @param status 新状态
     * @param attemptCount 已尝试次数
     * @param nextAttemptAt 下次尝试时间
     * @param lastError 最后错误，成功重开时为空
     * @return 是否写上
     */
    boolean recordReviewJobAttempt(String messageKey, ReviewJobStatus expected, ReviewJobStatus status,
                                   int attemptCount, LocalDateTime nextAttemptAt, String lastError);

    PlaybookDetail findPlaybook(String code, int version);
    List<PlaybookDetail> findPlaybooks();
    void savePlaybook(PlaybookDetail playbook);

    ReviewDetail findReview(long reviewId);
    List<ReviewDetail> findReviews();
    void saveReview(ReviewDetail review);

    List<CheckSummary> findChecks(long reviewId);
    void saveCheck(long reviewId, CheckSummary check);
    List<CoverageItem> findCoverage(long reviewId);
    void saveCoverage(long reviewId, CoverageItem coverage);
    List<FindingItem> findFindings(long reviewId);
    void saveFinding(long reviewId, long checkExecutionId, FindingItem finding);
    List<RevisionItem> findRevisions(long reviewId);
    void saveRevision(long reviewId, RevisionItem revision);

    void saveSignoff(String reviewerId, SignOffResult signoff);
    void saveExport(ExportDetail<?> export);
    ExportDetail<?> findExport(long exportId);

    LegalBasisSnapshotDetail findLegalBasis(long snapshotId);
    List<LegalBasisSnapshotDetail> findLegalBases();
    void saveLegalBasis(LegalBasisSnapshotDetail detail);
    void saveLegalBasisReview(long snapshotId, LegalBasisSnapshotDetail.ReviewRecord record);

    record StoredDocument(DocumentUpload upload, DocumentDetail detail, byte[] originalBytes,
                          String canonicalText, List<Long> clauseIds) {
        public StoredDocument {
            originalBytes = originalBytes.clone();
            clauseIds = List.copyOf(clauseIds);
        }
    }

    record Clause(long id, long documentId, String code, String text, int start, int end) {
    }

    /**
     * 一条要素单元格。文本、数值、责任上限基础和主体哪一方可空，由类型决定哪一列有值。
     *
     * @param id 主键
     * @param documentId 文档
     * @param clauseId 条款
     * @param entityType 十类之一
     * @param source 解析器或模型
     * @param status 单来源、两边一致或冲突
     * @param valueType 值落在哪一列
     * @param textValue 文本值，可空
     * @param numberValue 数值，可空。金额单位是分，天数和万分比是整数
     * @param liabilityCapBasis 责任上限基础，可空
     * @param partySide 主体哪一方，可空
     * @param rawText 原文切片
     * @param charStart 规范文本起点
     * @param charEnd 规范文本终点
     */
    record Cell(long id, long documentId, long clauseId, EntityType entityType, EntitySource source,
                EntityCellStatus status, EntityValueType valueType, String textValue, BigDecimal numberValue,
                LiabilityCapBasis liabilityCapBasis, PartySide partySide, String rawText, int charStart,
                int charEnd) {

        /**
         * 换一个主键，其余字段不变。
         *
         * @param nextId 新主键
         * @return 新单元格
         */
        public Cell withId(long nextId) {
            return new Cell(nextId, documentId, clauseId, entityType, source, status, valueType, textValue,
                    numberValue, liabilityCapBasis, partySide, rawText, charStart, charEnd);
        }

        /**
         * 换一个状态，其余字段不变。
         *
         * @param nextStatus 新状态
         * @return 新单元格
         */
        public Cell withStatus(EntityCellStatus nextStatus) {
            return new Cell(id, documentId, clauseId, entityType, source, nextStatus, valueType, textValue,
                    numberValue, liabilityCapBasis, partySide, rawText, charStart, charEnd);
        }
    }

    /**
     * 一个审查阶段的输入和输出哈希。
     *
     * @param id 主键
     * @param reviewId 审查
     * @param stage 阶段
     * @param inputSha256 输入哈希
     * @param outputSha256 输出哈希
     */
    record ReviewStep(long id, long reviewId, ReviewStage stage, String inputSha256, String outputSha256) {
    }

    /**
     * 一次审查阶段投递。队列里只有审查、阶段和输入哈希，没有合同正文。
     *
     * @param id 主键
     * @param reviewId 审查
     * @param stage 阶段
     * @param inputSha256 输入哈希
     * @param messageKey 幂等键
     * @param status 投递状态
     * @param attemptCount 已尝试次数
     * @param nextAttemptAt 下次尝试时间
     * @param lastError 最后错误
     */
    record ReviewJob(long id, long reviewId, ReviewStage stage, String inputSha256, String messageKey,
                     ReviewJobStatus status, int attemptCount, LocalDateTime nextAttemptAt, String lastError) {

        /**
         * 新建一条还没有尝试过的投递。
         *
         * @param id 主键
         * @param reviewId 审查
         * @param stage 阶段
         * @param inputSha256 输入哈希
         * @param messageKey 幂等键
         * @param status 投递状态
         */
        public ReviewJob(long id, long reviewId, ReviewStage stage, String inputSha256, String messageKey,
                         ReviewJobStatus status) {
            this(id, reviewId, stage, inputSha256, messageKey, status, 0, null, null);
        }
    }
}
