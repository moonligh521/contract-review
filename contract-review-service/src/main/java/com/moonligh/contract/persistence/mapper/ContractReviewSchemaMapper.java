package com.moonligh.contract.persistence.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 合同审查库表初始化，风格对齐挂号助手 SchemaMapper。
 */
@Mapper
public interface ContractReviewSchemaMapper {

    /** 确保表 `matter` 存在：审查事项。 */
    void ensureMatter();

    /** 确保表 `matter_grant` 存在：事项读取授权。 */
    void ensureMatterGrant();

    /** 确保表 `document` 存在：合同文档。 */
    void ensureDocument();

    /** 确保表 `source_anchor` 存在：DOCX来源锚点。 */
    void ensureSourceAnchor();

    /** 确保表 `clause` 存在：合同条款。 */
    void ensureClause();

    /** 确保表 `entity_cell` 存在：抽取要素单元格。 */
    void ensureEntityCell();

    /**
     * 当前库里这张表有没有这一列。
     *
     * @param tableName 表名
     * @param columnName 列名
     * @return 有则 1，没有则 0
     */
    int countColumn(@Param("tableName") String tableName, @Param("columnName") String columnName);

    /** 已有 `entity_cell` 补上主体哪一方。列已经在时不要调用。 */
    void ensureEntityCellPartySide();

    /** 确保表 `playbook` 存在：审查规则包。 */
    void ensurePlaybook();

    /** 确保表 `review` 存在：合同审查。 */
    void ensureReview();

    /** 确保表 `execution_snapshot` 存在：执行依赖快照。 */
    void ensureExecutionSnapshot();

    /** 确保表 `review_step` 存在：审查阶段审计。 */
    void ensureReviewStep();

    /** 确保表 `check_execution` 存在：检查执行汇总。 */
    void ensureCheckExecution();

    /** 确保表 `check_coverage` 存在：逐条款覆盖。 */
    void ensureCheckCoverage();

    /** 确保表 `coverage_evidence` 存在：覆盖证据。 */
    void ensureCoverageEvidence();

    /** 确保表 `finding` 存在：审查发现。 */
    void ensureFinding();

    /** 确保表 `finding_evidence` 存在：发现证据。 */
    void ensureFindingEvidence();

    /** 确保表 `legal_basis_snapshot` 存在：法条快照。 */
    void ensureLegalBasisSnapshot();

    /** 已有库补 `legal_basis_snapshot.extra_json`。列已经在时不要调用。 */
    void ensureLegalBasisExtraJson();

    /** 确保表 `legal_basis_review_record` 存在：法条复核记录。 */
    void ensureLegalBasisReviewRecord();

    /** 确保表 `finding_legal_basis` 存在：发现与法条关联。 */
    void ensureFindingLegalBasis();

    /** 确保表 `revision` 存在：条款修订。 */
    void ensureRevision();

    /** 确保表 `revision_flag` 存在：修订标志。 */
    void ensureRevisionFlag();

    /** 确保表 `signoff` 存在：审查签核。 */
    void ensureSignoff();

    /** 确保表 `review_export` 存在：审查导出。 */
    void ensureReviewExport();

    /** 确保表 `review_job` 存在：审查Outbox任务。 */
    void ensureReviewJob();

    /** 确保表 `idempotency_record` 存在：持久幂等响应。 */
    void ensureIdempotencyRecord();

    /** 确保表 `id_alloc` 存在：显式主键分配。 */
    void ensureIdAlloc();

    /** 确保表 `audit_read` 存在：审计查询留痕。 */
    void ensureAuditRead();

}
