package com.moonligh.contract.config;

import com.moonligh.contract.persistence.mapper.ContractReviewSchemaMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 启动时确保合同审查表存在，对齐挂号助手 SchemaGuard。
 */
@Component
@Profile("!test")
public class ContractReviewSchemaGuard {

    private final ContractReviewSchemaMapper schema;

    public ContractReviewSchemaGuard(ContractReviewSchemaMapper schema) {
        this.schema = schema;
    }

    @PostConstruct
    public void ensureSchema() {
        schema.ensureMatter();
        schema.ensureMatterGrant();
        schema.ensureDocument();
        schema.ensureSourceAnchor();
        schema.ensureClause();
        schema.ensureEntityCell();
        schema.ensureEntityCellPartySide();
        schema.ensurePlaybook();
        schema.ensureReview();
        schema.ensureExecutionSnapshot();
        schema.ensureReviewStep();
        schema.ensureCheckExecution();
        schema.ensureCheckCoverage();
        schema.ensureCoverageEvidence();
        schema.ensureFinding();
        schema.ensureFindingEvidence();
        schema.ensureLegalBasisSnapshot();
        schema.ensureLegalBasisExtraJson();
        schema.ensureLegalBasisReviewRecord();
        schema.ensureFindingLegalBasis();
        schema.ensureRevision();
        schema.ensureRevisionFlag();
        schema.ensureSignoff();
        schema.ensureReviewExport();
        schema.ensureReviewJob();
        schema.ensureIdempotencyRecord();
        schema.ensureIdAlloc();
        schema.ensureAuditRead();
    }
}
