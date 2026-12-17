package com.moonligh.contract.store;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.document.SourceAnchorDto;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.EntityCellStatus;
import com.moonligh.contract.api.enums.DocumentPart;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.Gate;
import com.moonligh.contract.api.enums.PlaybookStatus;
import com.moonligh.contract.api.enums.RevisionTargetType;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.ReviewStage;
import com.moonligh.contract.api.enums.SignOffDecision;
import com.moonligh.contract.api.enums.SignOffOutcome;
import com.moonligh.contract.api.export.ExportDetail;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.playbook.PlaybookDetail;
import com.moonligh.contract.api.revision.RevisionItem;
import com.moonligh.contract.api.revision.RevisionTargetDto;
import com.moonligh.contract.api.review.EvidenceDto;
import com.moonligh.contract.api.review.CheckSummary;
import com.moonligh.contract.api.review.CoverageFilter;
import com.moonligh.contract.api.review.CoverageItem;
import com.moonligh.contract.api.review.ExecutionSnapshotDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.api.review.PlaybookReference;
import com.moonligh.contract.api.review.ReviewCounts;
import com.moonligh.contract.api.review.ReviewDetail;
import com.moonligh.contract.api.review.ReviewFailure;
import com.moonligh.contract.api.signoff.SignOffResult;
import com.moonligh.contract.persistence.PlaybookBody;
import com.moonligh.contract.persistence.entity.CheckCoverageEntity;
import com.moonligh.contract.persistence.entity.CheckExecutionEntity;
import com.moonligh.contract.persistence.entity.ClauseEntity;
import com.moonligh.contract.persistence.entity.DocumentEntity;
import com.moonligh.contract.persistence.entity.EntityCellEntity;
import com.moonligh.contract.persistence.entity.ExecutionSnapshotEntity;
import com.moonligh.contract.persistence.entity.FindingEntity;
import com.moonligh.contract.persistence.entity.FindingEvidenceEntity;
import com.moonligh.contract.persistence.entity.LegalBasisReviewRecordEntity;
import com.moonligh.contract.persistence.entity.LegalBasisSnapshotEntity;
import com.moonligh.contract.persistence.entity.MatterEntity;
import com.moonligh.contract.persistence.entity.PlaybookEntity;
import com.moonligh.contract.persistence.entity.ReviewEntity;
import com.moonligh.contract.persistence.entity.ReviewExportEntity;
import com.moonligh.contract.persistence.entity.RevisionEntity;
import com.moonligh.contract.persistence.entity.RevisionFlagEntity;
import com.moonligh.contract.persistence.entity.SignoffEntity;
import com.moonligh.contract.persistence.entity.SourceAnchorEntity;
import com.moonligh.contract.persistence.mapper.CheckCoverageMapper;
import com.moonligh.contract.persistence.mapper.CheckExecutionMapper;
import com.moonligh.contract.persistence.mapper.ClauseMapper;
import com.moonligh.contract.persistence.mapper.DocumentMapper;
import com.moonligh.contract.persistence.mapper.MapperCellMapper;
import com.moonligh.contract.persistence.mapper.ExecutionSnapshotMapper;
import com.moonligh.contract.persistence.mapper.FindingEvidenceMapper;
import com.moonligh.contract.persistence.mapper.FindingMapper;
import com.moonligh.contract.persistence.mapper.IdAllocMapper;
import com.moonligh.contract.persistence.mapper.LegalBasisReviewRecordMapper;
import com.moonligh.contract.persistence.mapper.LegalBasisSnapshotMapper;
import com.moonligh.contract.persistence.mapper.MatterMapper;
import com.moonligh.contract.persistence.mapper.PlaybookMapper;
import com.moonligh.contract.persistence.mapper.ReviewExportMapper;
import com.moonligh.contract.persistence.mapper.ReviewMapper;
import com.moonligh.contract.persistence.mapper.RevisionFlagMapper;
import com.moonligh.contract.persistence.entity.ReviewJobEntity;
import com.moonligh.contract.persistence.entity.ReviewStepEntity;
import com.moonligh.contract.persistence.mapper.ReviewJobMapper;
import com.moonligh.contract.persistence.mapper.ReviewStepMapper;
import com.moonligh.contract.persistence.mapper.RevisionMapper;
import com.moonligh.contract.persistence.mapper.SignoffMapper;
import com.moonligh.contract.persistence.mapper.SourceAnchorMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * 生产环境合同审查持久化，把领域对象落到 MySQL。
 */
@Repository
@Profile("!test")
@Transactional
public class MybatisContractStore implements ContractRepository {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final LocalDate DEFAULT_DATE = LocalDate.of(1970, 1, 1);

    private final IdAllocMapper idAllocMapper;
    private final MatterMapper matterMapper;
    private final DocumentMapper documentMapper;
    private final SourceAnchorMapper sourceAnchorMapper;
    private final ClauseMapper clauseMapper;
    private final PlaybookMapper playbookMapper;
    private final ReviewMapper reviewMapper;
    private final ExecutionSnapshotMapper executionSnapshotMapper;
    private final CheckExecutionMapper checkExecutionMapper;
    private final CheckCoverageMapper checkCoverageMapper;
    private final FindingMapper findingMapper;
    /** 发现引用。 */
    private final FindingEvidenceMapper findingEvidenceMapper;
    private final RevisionMapper revisionMapper;
    private final RevisionFlagMapper revisionFlagMapper;
    private final SignoffMapper signoffMapper;
    private final ReviewExportMapper reviewExportMapper;
    private final LegalBasisSnapshotMapper legalBasisSnapshotMapper;
    private final LegalBasisReviewRecordMapper legalBasisReviewRecordMapper;
    private final MapperCellMapper cellMapper;
    private final ReviewStepMapper reviewStepMapper;
    private final ReviewJobMapper reviewJobMapper;
    private final ObjectMapper mapper;
    /** 原文和规范文本的加解密。 */
    private final DocumentBodyCipher cipher;

    public MybatisContractStore(IdAllocMapper idAllocMapper,
                                MatterMapper matterMapper,
                                DocumentMapper documentMapper,
                                SourceAnchorMapper sourceAnchorMapper,
                                ClauseMapper clauseMapper,
                                PlaybookMapper playbookMapper,
                                ReviewMapper reviewMapper,
                                ExecutionSnapshotMapper executionSnapshotMapper,
                                CheckExecutionMapper checkExecutionMapper,
                                CheckCoverageMapper checkCoverageMapper,
                                FindingMapper findingMapper,
                                FindingEvidenceMapper findingEvidenceMapper,
                                RevisionMapper revisionMapper,
                                RevisionFlagMapper revisionFlagMapper,
                                SignoffMapper signoffMapper,
                                ReviewExportMapper reviewExportMapper,
                                LegalBasisSnapshotMapper legalBasisSnapshotMapper,
                                LegalBasisReviewRecordMapper legalBasisReviewRecordMapper,
                                MapperCellMapper cellMapper,
                                ReviewStepMapper reviewStepMapper,
                                ReviewJobMapper reviewJobMapper,
                                ObjectMapper mapper,
                                @Value("${contract.data-key:}") String dataKey) {
        this.idAllocMapper = idAllocMapper;
        this.matterMapper = matterMapper;
        this.documentMapper = documentMapper;
        this.sourceAnchorMapper = sourceAnchorMapper;
        this.clauseMapper = clauseMapper;
        this.playbookMapper = playbookMapper;
        this.reviewMapper = reviewMapper;
        this.executionSnapshotMapper = executionSnapshotMapper;
        this.checkExecutionMapper = checkExecutionMapper;
        this.checkCoverageMapper = checkCoverageMapper;
        this.findingMapper = findingMapper;
        this.findingEvidenceMapper = findingEvidenceMapper;
        this.revisionMapper = revisionMapper;
        this.revisionFlagMapper = revisionFlagMapper;
        this.signoffMapper = signoffMapper;
        this.reviewExportMapper = reviewExportMapper;
        this.legalBasisSnapshotMapper = legalBasisSnapshotMapper;
        this.legalBasisReviewRecordMapper = legalBasisReviewRecordMapper;
        this.cellMapper = cellMapper;
        this.reviewStepMapper = reviewStepMapper;
        this.reviewJobMapper = reviewJobMapper;
        this.mapper = mapper;
        this.cipher = new DocumentBodyCipher(dataKey);
    }

    @Override
    public long nextId() {
        idAllocMapper.ensureRow();
        idAllocMapper.increment();
        Long id = idAllocMapper.lastInsertId();
        if (id == null || id <= 0) {
            throw new IllegalStateException("主键分配失败");
        }
        return id;
    }

    @Override
    public MatterDetail findMatter(long matterId) {
        return toMatter(matterMapper.findById(matterId));
    }

    @Override
    public void saveMatter(MatterDetail matter) {
        MatterEntity entity = new MatterEntity();
        entity.setId(matter.getMatterId());
        entity.setTenantId("example");
        entity.setTitle(matter.getTitle());
        entity.setContractType(matter.getContractType());
        entity.setStance(matter.getStance());
        entity.setPosture(matter.getPosture());
        entity.setLegalAsOfDate(matter.getLegalAsOfDate() == null ? LocalDate.now() : matter.getLegalAsOfDate());
        entity.setCreatedBy(blankTo(matter.getCreatedBy(), "system"));
        entity.setCreatedAt(toLocal(matter.getCreatedAt()));
        entity.setUpdatedAt(toLocal(matter.getCreatedAt()));
        if (matterMapper.findById(entity.getId()) == null) {
            matterMapper.insert(entity);
        }
    }

    @Override
    public int countDocuments(long matterId) {
        return matterMapper.countDocuments(matterId);
    }

    @Override
    public List<Long> findDocumentIds(long matterId) {
        List<Long> ids = matterMapper.findDocumentIds(matterId);
        return ids == null ? List.of() : ids;
    }

    @Override
    public void saveGrant(long matterId, String accountId, String actorId) {
        // 已有授权时不再插入第二行。
        if (isGranted(matterId, accountId)) {
            return;
        }
        matterMapper.insertGrant(matterId, accountId, actorId, LocalDateTime.now(ZONE));
    }

    @Override
    public boolean isGranted(long matterId, String accountId) {
        return matterMapper.countGrant(matterId, accountId) > 0;
    }

    @Override
    public int countReviews(long matterId) {
        return matterMapper.countReviews(matterId);
    }

    @Override
    public StoredDocument findDocument(long documentId) {
        DocumentEntity entity = documentMapper.findById(documentId);
        if (entity == null) {
            return null;
        }
        List<ClauseEntity> clauses = clauseMapper.findByDocumentId(documentId);
        List<Long> clauseIds = clauses.stream().map(ClauseEntity::getId).toList();
        List<SourceAnchorDto> anchors = sourceAnchorMapper.findByDocumentId(documentId)
                .stream().map(this::toAnchor).toList();
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(entity.getId());
        upload.setMatterId(entity.getMatterId());
        upload.setRole(entity.getRole());
        upload.setFileName(entity.getFileName());
        upload.setMediaType(entity.getMediaType());
        upload.setSize(entity.getOriginalSize() == null ? 0L : entity.getOriginalSize());
        upload.setContentSha256(entity.getContentSha256() == null ? entity.getFileSha256() : entity.getContentSha256());
        upload.setParseStatus(entity.getParseStatus());
        upload.setCreatedAt(toInstant(entity.getCreatedAt()));
        DocumentDetail detail = new DocumentDetail();
        detail.setDocumentId(entity.getId());
        detail.setMatterId(entity.getMatterId());
        detail.setRole(entity.getRole());
        detail.setFileName(entity.getFileName());
        detail.setContentSha256(upload.getContentSha256());
        detail.setParseStatus(entity.getParseStatus());
        detail.setSegmentMode(entity.getSegmentMode());
        detail.setClauseCount(clauses.size());
        detail.setSourceUnitCount(anchors.size());
        detail.setIncludedSourceUnitCount((int) anchors.stream()
                .filter(SourceAnchorDto::isIncludedInReview).count());
        detail.setSourceAnchors(new ArrayList<>(anchors));
        detail.setUpdatedAt(toInstant(entity.getUpdatedAt()));
        return new StoredDocument(upload, detail, new byte[0],
                cipher.openText(entity.getCanonicalText()), clauseIds);
    }

    @Override
    public byte[] findOriginalBytes(long documentId) {
        return cipher.openBytes(documentMapper.findOriginalBytes(documentId));
    }

    /** 写入文档行。 */
    @Override
    public void saveDocument(StoredDocument document) {
        DocumentUpload upload = document.upload();
        DocumentDetail detail = document.detail();
        DocumentEntity entity = new DocumentEntity();
        entity.setId(upload.getDocumentId());
        entity.setMatterId(upload.getMatterId());
        entity.setRole(upload.getRole());
        entity.setFileName(blankTo(upload.getFileName(), "document"));
        entity.setMediaType(blankTo(upload.getMediaType(), "application/octet-stream"));
        /** 文件哈希取原始字节，不抄内容哈希。 */
        entity.setFileSha256(Digests.sha256Hex(document.originalBytes()));
        entity.setContentSha256(detail.getContentSha256() == null ? entity.getFileSha256() : detail.getContentSha256());
        entity.setCanonicalText(cipher.sealText(document.canonicalText()));
        entity.setOriginalBytes(cipher.sealBytes(document.originalBytes()));
        entity.setParseStatus(upload.getParseStatus());
        entity.setSegmentMode(detail.getSegmentMode());
        entity.setCreatedAt(toLocal(upload.getCreatedAt()));
        entity.setUpdatedAt(toLocal(detail.getUpdatedAt() == null ? upload.getCreatedAt() : detail.getUpdatedAt()));
        if (documentMapper.findById(entity.getId()) == null) {
            documentMapper.insert(entity);
        } else {
            documentMapper.update(entity);
        }
        if (sourceAnchorMapper.findByDocumentId(entity.getId()).isEmpty()
                && detail.getSourceAnchors() != null) {
            LocalDateTime now = entity.getCreatedAt() == null ? LocalDateTime.now(ZONE) : entity.getCreatedAt();
            for (SourceAnchorDto anchor : detail.getSourceAnchors()) {
                SourceAnchorEntity row = new SourceAnchorEntity();
                row.setId(anchor.getAnchorId());
                row.setDocumentId(entity.getId());
                row.setSourceUnitCode(blankTo(anchor.getSourceUnitCode(), "U-" + anchor.getAnchorId()));
                row.setDocumentPart(anchor.getDocumentPart() == null ? DocumentPart.BODY : anchor.getDocumentPart());
                row.setRunStart(anchor.getRunStart() == null ? 0 : anchor.getRunStart());
                row.setRunEnd(anchor.getRunEnd() == null ? 0 : anchor.getRunEnd());
                row.setSourceText(anchor.getSourceText() == null ? "" : anchor.getSourceText());
                row.setCanonicalStart(anchor.getCanonicalStart() == null ? 0 : anchor.getCanonicalStart());
                row.setCanonicalEnd(anchor.getCanonicalEnd() == null ? 0 : anchor.getCanonicalEnd());
                row.setIncludedInReview(anchor.isIncludedInReview());
                row.setExclusionReason(anchor.getExclusionReason());
                row.setCreatedAt(now);
                sourceAnchorMapper.insert(row);
            }
        }
    }

    @Override
    public void saveClause(Clause clause) {
        ClauseEntity entity = new ClauseEntity();
        entity.setId(clause.id());
        entity.setDocumentId(clause.documentId());
        entity.setClauseCode(clause.code());
        entity.setHeading(heading(clause.text()));
        entity.setCharStart(clause.start());
        entity.setCharEnd(clause.end());
        entity.setCreatedAt(LocalDateTime.now(ZONE));
        if (clauseMapper.findById(clause.id()) == null) {
            clauseMapper.insert(entity);
        } else {
            clauseMapper.update(entity);
        }
    }

    @Override
    public Clause findClause(long clauseId) {
        ClauseEntity entity = clauseMapper.findById(clauseId);
        if (entity == null) {
            return null;
        }
        String text = entity.getHeading() == null ? "" : entity.getHeading();
        DocumentEntity document = documentMapper.findById(entity.getDocumentId());
        String canonical = document == null ? "" : cipher.openText(document.getCanonicalText());
        if (document != null
                && entity.getCharStart() != null && entity.getCharEnd() != null
                && entity.getCharStart() >= 0
                && entity.getCharEnd() <= canonical.length()
                && entity.getCharStart() <= entity.getCharEnd()) {
            text = canonical.substring(entity.getCharStart(), entity.getCharEnd());
        }
        return new Clause(entity.getId(), entity.getDocumentId(), entity.getClauseCode(),
                text, entity.getCharStart(), entity.getCharEnd());
    }

    /** 写入一条要素单元格。 */
    @Override
    public void saveCell(Cell cell) {
        EntityCellEntity entity = new EntityCellEntity();
        entity.setId(cell.id());
        entity.setDocumentId(cell.documentId());
        entity.setClauseId(cell.clauseId());
        entity.setPartySide(cell.partySide());
        entity.setEntityType(cell.entityType());
        entity.setSource(cell.source());
        entity.setStatus(cell.status());
        entity.setValueType(cell.valueType());
        entity.setTextValue(cell.textValue());
        entity.setNumberValue(cell.numberValue());
        entity.setLiabilityCapBasis(cell.liabilityCapBasis());
        entity.setRawText(cell.rawText());
        entity.setCharStart(cell.charStart());
        entity.setCharEnd(cell.charEnd());
        LocalDateTime now = LocalDateTime.now(ZONE);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        cellMapper.insert(entity);
    }

    /** 按文档读出单元格。没有则返回空列表。 */
    @Override
    public List<Cell> findCells(long documentId) {
        List<EntityCellEntity> rows = cellMapper.findByDocumentId(documentId);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<Cell> cells = new ArrayList<>();
        for (EntityCellEntity entity : rows) {
            cells.add(toCell(entity));
        }
        return cells;
    }

    /** 更新单元格状态。 */
    @Override
    public void updateCellStatus(long cellId, EntityCellStatus status) {
        cellMapper.updateStatus(cellId, status, LocalDateTime.now(ZONE));
    }

    /** 写入一条阶段哈希。 */
    @Override
    public void saveReviewStep(ReviewStep step) {
        ReviewStepEntity entity = new ReviewStepEntity();
        entity.setId(step.id());
        entity.setReviewId(step.reviewId());
        entity.setStage(step.stage());
        entity.setInputSha256(step.inputSha256());
        entity.setOutputSha256(step.outputSha256());
        entity.setCreatedAt(LocalDateTime.now(ZONE));
        reviewStepMapper.insert(entity);
    }

    /** 按审查读取阶段哈希。 */
    @Override
    public List<ReviewStep> findReviewSteps(long reviewId) {
        List<ReviewStepEntity> rows = reviewStepMapper.findByReviewId(reviewId);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<ReviewStep> steps = new ArrayList<>();
        for (ReviewStepEntity row : rows) {
            steps.add(new ReviewStep(row.getId(), row.getReviewId(), row.getStage(),
                    row.getInputSha256(), row.getOutputSha256()));
        }
        return steps;
    }

    /** 写入一条投递记录。 */
    @Override
    public void saveReviewJob(ReviewJob job) {
        ReviewJobEntity entity = new ReviewJobEntity();
        entity.setId(job.id());
        entity.setReviewId(job.reviewId());
        entity.setStage(job.stage());
        entity.setInputSha256(job.inputSha256());
        entity.setMessageKey(job.messageKey());
        entity.setStatus(job.status());
        entity.setAttemptCount(job.attemptCount());
        entity.setNextAttemptAt(job.nextAttemptAt() == null ? LocalDateTime.now(ZONE) : job.nextAttemptAt());
        entity.setLastError(job.lastError());
        entity.setCreatedAt(LocalDateTime.now(ZONE));
        entity.setUpdatedAt(entity.getCreatedAt());
        reviewJobMapper.insert(entity);
    }

    /** 按幂等键读取投递记录。 */
    @Override
    public ReviewJob findReviewJob(String messageKey) {
        ReviewJobEntity row = reviewJobMapper.findByMessageKey(messageKey);
        if (row == null) {
            return null;
        }
        return toJob(row);
    }

    /** 到点的待投递任务。 */
    @Override
    public List<ReviewJob> findDueReviewJobs(LocalDateTime now, int limit) {
        return reviewJobMapper.findDue(com.moonligh.contract.api.enums.ReviewJobStatus.PENDING, now, limit)
                .stream().map(MybatisContractStore::toJob).toList();
    }

    /** 记下一次投递尝试。 */
    @Override
    public boolean recordReviewJobAttempt(String messageKey, com.moonligh.contract.api.enums.ReviewJobStatus expected,
                                          com.moonligh.contract.api.enums.ReviewJobStatus status,
                                          int attemptCount, LocalDateTime nextAttemptAt, String lastError) {
        return reviewJobMapper.recordAttempt(messageKey, expected, status, attemptCount, nextAttemptAt,
                lastError, LocalDateTime.now(ZONE)) == 1;
    }

    /** 表行转成投递记录。 */
    private static ReviewJob toJob(com.moonligh.contract.persistence.entity.ReviewJobEntity row) {
        return new ReviewJob(row.getId(), row.getReviewId(), row.getStage(), row.getInputSha256(),
                row.getMessageKey(), row.getStatus(),
                row.getAttemptCount() == null ? 0 : row.getAttemptCount(),
                row.getNextAttemptAt(), row.getLastError());
    }

    /** 更新投递状态。 */
    @Override
    public boolean updateReviewJobStatus(String messageKey,
                                         com.moonligh.contract.api.enums.ReviewJobStatus expected,
                                         com.moonligh.contract.api.enums.ReviewJobStatus status) {
        return reviewJobMapper.updateStatus(messageKey, expected, status, LocalDateTime.now(ZONE)) == 1;
    }

    /** 把表行转成单元格。空文本按空串。 */
    private static Cell toCell(EntityCellEntity entity) {
        int start = entity.getCharStart() == null ? 0 : entity.getCharStart();
        int end = entity.getCharEnd() == null ? start : entity.getCharEnd();
        return new Cell(entity.getId(), entity.getDocumentId(),
                entity.getClauseId() == null ? 0L : entity.getClauseId(),
                entity.getEntityType(), entity.getSource(), entity.getStatus(), entity.getValueType(),
                entity.getTextValue(), entity.getNumberValue(), entity.getLiabilityCapBasis(),
                entity.getPartySide(), entity.getRawText() == null ? "" : entity.getRawText(), start, end);
    }

    @Override
    public PlaybookDetail findPlaybook(String code, int version) {
        return toPlaybook(playbookMapper.findByCodeVersion(code, version));
    }

    @Override
    public List<PlaybookDetail> findPlaybooks() {
        return playbookMapper.findAll().stream().map(this::toPlaybook).toList();
    }

    @Override
    public void savePlaybook(PlaybookDetail playbook) {
        PlaybookEntity entity = new PlaybookEntity();
        entity.setId(playbook.getId());
        entity.setPlaybookCode(playbook.getPlaybookCode());
        entity.setVersion(playbook.getVersion());
        entity.setContractType(playbook.getContractType());
        entity.setStance(playbook.getStance());
        entity.setPosture(playbook.getPosture());
        entity.setStatus(playbook.getStatus());
        entity.setContentSha256(playbook.getContentSha256());
        entity.setBodyJson(writeJson(toBody(playbook)));
        entity.setCreatedBy(blankTo(playbook.getCreatedBy(), "system"));
        if (playbook.getStatus() == PlaybookStatus.VALIDATED
                || playbook.getStatus() == PlaybookStatus.PUBLISHED) {
            entity.setValidatedAt(toLocal(playbook.getUpdatedAt()));
        }
        entity.setPublishedAt(toLocal(playbook.getPublishedAt()));
        entity.setCreatedAt(toLocal(playbook.getCreatedAt()));
        entity.setUpdatedAt(toLocal(playbook.getUpdatedAt() == null
                ? playbook.getCreatedAt() : playbook.getUpdatedAt()));
        if (playbookMapper.findById(entity.getId()) == null) {
            playbookMapper.insert(entity);
        } else {
            playbookMapper.update(entity);
        }
    }

    @Override
    public ReviewDetail findReview(long reviewId) {
        return toReview(reviewMapper.findById(reviewId));
    }

    @Override
    public List<ReviewDetail> findReviews() {
        return reviewMapper.findAll().stream().map(this::toReview).toList();
    }

    @Override
    public void saveReview(ReviewDetail review) {
        ReviewEntity entity = new ReviewEntity();
        entity.setId(review.getReviewId());
        entity.setMatterId(review.getMatterId());
        entity.setDocumentId(review.getDocumentId());
        PlaybookReference playbook = review.getPlaybook();
        entity.setPlaybookId(playbook == null ? 0L : playbook.getId());
        entity.setPlaybookCode(playbook == null ? "" : playbook.getPlaybookCode());
        entity.setPlaybookVersion(playbook == null ? 0 : playbook.getVersion());
        entity.setStage(review.getStage());
        if (review.getExecutionSnapshot() != null) {
            entity.setSegmenterVersion(review.getExecutionSnapshot().getSegmenterVersion());
            entity.setModelId(review.getExecutionSnapshot().getModelId());
        }
        if (review.getFailure() != null) {
            entity.setFailureCode(review.getFailure().getInternalReasonCode());
            entity.setFailureMessage(review.getFailure().getMessage());
            entity.setFailedStage(review.getFailure().getFailedStage());
        }
        entity.setReviewPackageSha256(review.getReviewPackageSha256());
        entity.setCreatedAt(toLocal(review.getCreatedAt()));
        entity.setUpdatedAt(toLocal(review.getUpdatedAt() == null ? review.getCreatedAt() : review.getUpdatedAt()));
        if (reviewMapper.findById(entity.getId()) == null) {
            reviewMapper.insert(entity);
        } else {
            reviewMapper.update(entity);
        }
        saveSnapshot(review);
    }

    @Override
    public List<CheckSummary> findChecks(long reviewId) {
        List<FindingItem> findings = findFindings(reviewId);
        PlaybookDetail playbook = playbookOf(reviewId);
        return checkExecutionMapper.findByReviewId(reviewId).stream().map(row -> {
            CheckSummary summary = new CheckSummary();
            summary.setCheckExecutionId(row.getId());
            summary.setCheckCode(row.getCheckCode());
            summary.setStatus(row.getStatus());
            summary.setCoverageStatus(row.getCoverageStatus());
            summary.setRequired(requiredOf(playbook, row.getCheckCode()));
            summary.setRedLine(Boolean.TRUE.equals(row.getRedLine()));
            summary.setSeverity(row.getSeverity());
            summary.setExpectedClauseCount(row.getExpectedClauseCount());
            summary.setCompletedClauseCount(row.getCompletedClauseCount());
            summary.setFailedClauseCount(row.getFailedClauseCount());
            summary.setFindingCount((int) findings.stream()
                    .filter(f -> row.getCheckCode().equals(f.getCheckCode())).count());
            summary.setCheckDefinitionSha256(row.getCheckDefinitionSha256());
            return summary;
        }).toList();
    }

    @Override
    public void saveCheck(long reviewId, CheckSummary check) {
        CheckExecutionEntity entity = new CheckExecutionEntity();
        entity.setId(check.getCheckExecutionId());
        entity.setReviewId(reviewId);
        entity.setCheckCode(check.getCheckCode());
        entity.setGate("liability-cap".equals(check.getCheckCode()) ? Gate.LIABILITY : Gate.PERFORMANCE);
        entity.setStatus(check.getStatus());
        entity.setCoverageStatus(check.getCoverageStatus());
        entity.setRiskType("liability-cap".equals(check.getCheckCode())
                ? RiskType.COMMERCIAL : RiskType.PERFORMANCE);
        entity.setSeverity(check.getSeverity());
        entity.setRedLine(check.isRedLine());
        entity.setAction(FindingAction.REPLACE);
        entity.setExpectedClauseCount(nvl(check.getExpectedClauseCount()));
        entity.setCompletedClauseCount(nvl(check.getCompletedClauseCount()));
        entity.setFailedClauseCount(nvl(check.getFailedClauseCount()));
        entity.setCheckDefinitionSha256(blankTo(check.getCheckDefinitionSha256(),
                Digests.sha256Hex(check.getCheckCode())));
        entity.setSortOrder(checkExecutionMapper.findByReviewId(reviewId).size());
        entity.setCreatedAt(LocalDateTime.now(ZONE));
        PlaybookDetail playbook = playbookOf(reviewId);
        if (playbook != null) {
            playbook.getRules().stream()
                    .filter(rule -> rule.getCheckCode().equals(check.getCheckCode()))
                    .findFirst()
                    .ifPresent(rule -> {
                        if (rule.getGate() != null) {
                            entity.setGate(rule.getGate());
                        }
                        if (rule.getRiskType() != null) {
                            entity.setRiskType(rule.getRiskType());
                        }
                        if (rule.getAction() != null) {
                            entity.setAction(rule.getAction());
                        }
                    });
        }
        CheckExecutionEntity current = checkExecutionMapper.findById(entity.getId());
        if (current == null) {
            checkExecutionMapper.insert(entity);
        } else {
            // 更新时保持原来的顺序，避免先插入再汇总时把序号改掉。
            entity.setSortOrder(current.getSortOrder());
            checkExecutionMapper.update(entity);
        }
    }

    @Override
    public List<CoverageItem> findCoverage(long reviewId) {
        return checkCoverageMapper.findByReviewId(reviewId).stream().map(row -> {
            CoverageItem item = new CoverageItem();
            item.setCheckExecutionId(row.getCheckExecutionId());
            item.setCheckCode(row.getCheckCode());
            item.setClauseId(row.getClauseId());
            item.setClauseCode(row.getClauseCode());
            item.setExecutionStatus(row.getExecutionStatus());
            item.setModelRelation(row.getModelRelation());
            if (row.getFilterCode() != null) {
                CoverageFilter filter = new CoverageFilter();
                filter.setFilterCode(row.getFilterCode());
                filter.setFilterVersion(row.getFilterVersion());
                filter.setReason(row.getFilterReason());
                item.setFilter(filter);
            }
            if (row.getErrorCode() != null && !row.getErrorCode().isBlank()) {
                try {
                    item.setErrorCode(Integer.valueOf(row.getErrorCode()));
                } catch (NumberFormatException ignored) {
                    item.setErrorCode(null);
                }
            }
            return item;
        }).toList();
    }

    @Override
    public void saveCoverage(long reviewId, CoverageItem coverage) {
        CheckCoverageEntity existing = checkCoverageMapper.findByExecutionAndClause(
                coverage.getCheckExecutionId(), coverage.getClauseId());
        // 已有待检查行时只改状态和关系。
        if (existing != null) {
            existing.setExecutionStatus(coverage.getExecutionStatus());
            existing.setModelRelation(coverage.getModelRelation());
            checkCoverageMapper.updateStatus(existing);
            return;
        }
        CheckCoverageEntity entity = new CheckCoverageEntity();
        entity.setId(nextId());
        entity.setCheckExecutionId(coverage.getCheckExecutionId());
        entity.setClauseId(coverage.getClauseId());
        entity.setExecutionStatus(coverage.getExecutionStatus());
        entity.setModelRelation(coverage.getModelRelation());
        if (coverage.getFilter() != null) {
            entity.setFilterCode(coverage.getFilter().getFilterCode());
            entity.setFilterVersion(coverage.getFilter().getFilterVersion());
            entity.setFilterReason(coverage.getFilter().getReason());
        }
        entity.setErrorCode(coverage.getErrorCode() == null ? null : String.valueOf(coverage.getErrorCode()));
        entity.setCreatedAt(LocalDateTime.now(ZONE));
        checkCoverageMapper.insert(entity);
    }

    @Override
    public List<FindingItem> findFindings(long reviewId) {
        return findingMapper.findByReviewId(reviewId).stream().map(row -> {
            FindingItem item = new FindingItem();
            item.setFindingId(row.getId());
            item.setFindingKind(row.getFindingKind());
            item.setCheckCode(row.getCheckCode());
            item.setRiskType(row.getRiskType());
            item.setStatus(row.getStatus());
            item.setSeverity(row.getSeverity());
            item.setRedLine(Boolean.TRUE.equals(row.getRedLine()));
            item.setAction(row.getAction());
            item.setFactDate(row.getFactDate());
            item.setClauseId(row.getClauseId());
            item.setClauseCode(row.getClauseCode());
            item.setAbsenceCoverageCheckExecutionId(row.getAbsenceCoverageCheckExecutionId());
            attachEvidences(item);
            return item;
        }).toList();
    }

    /** 读回这条发现的引用。第一条同时放回 evidence。 */
    private void attachEvidences(FindingItem item) {
        // 没有主键时没有可查的引用。
        if (item.getFindingId() == null) {
            return;
        }
        List<FindingEvidenceEntity> rows = findingEvidenceMapper.findByFindingId(item.getFindingId());
        // 没有引用行就保持空。
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<EvidenceDto> quotes = new ArrayList<>();
        // 按库里的顺序还原引用。
        for (FindingEvidenceEntity row : rows) {
            EvidenceDto evidence = new EvidenceDto();
            evidence.setQuote(row.getQuote() == null ? "" : row.getQuote());
            evidence.setCharStart(row.getCharStart() == null ? 0 : row.getCharStart());
            evidence.setCharEnd(row.getCharEnd() == null ? 0 : row.getCharEnd());
            quotes.add(evidence);
        }
        item.setEvidences(quotes);
        item.setEvidence(quotes.getFirst());
    }

    @Override
    public void saveFinding(long reviewId, long checkExecutionId, FindingItem finding) {
        FindingEntity entity = new FindingEntity();
        entity.setId(finding.getFindingId());
        entity.setReviewId(reviewId);
        entity.setCheckExecutionId(checkExecutionId);
        entity.setCheckCode(finding.getCheckCode());
        entity.setFindingKind(finding.getFindingKind());
        entity.setRiskType(finding.getRiskType());
        entity.setStatus(finding.getStatus());
        entity.setSeverity(finding.getSeverity());
        entity.setRedLine(finding.isRedLine());
        entity.setAction(finding.getAction() == null ? FindingAction.REPLACE : finding.getAction());
        entity.setFactDate(finding.getFactDate());
        entity.setClauseId(finding.getClauseId());
        entity.setAbsenceCoverageCheckExecutionId(finding.getAbsenceCoverageCheckExecutionId());
        entity.setSummary(blankTo(finding.getCheckCode(), "finding"));
        entity.setDedupKey(FindingDedup.key(finding));
        entity.setCreatedAt(LocalDateTime.now(ZONE));
        findingMapper.insert(entity);
        insertEvidences(finding);
    }

    /** 按顺序写入引用。没有引用时不插入。 */
    private void insertEvidences(FindingItem finding) {
        List<EvidenceDto> quotes = quotesOf(finding);
        int order = 0;
        // 每条引用一行，顺序与传入列表一致。
        for (EvidenceDto quote : quotes) {
            FindingEvidenceEntity row = new FindingEvidenceEntity();
            row.setFindingId(finding.getFindingId());
            row.setQuote(quote.getQuote() == null ? "" : quote.getQuote());
            row.setCharStart(quote.getCharStart() == null ? 0 : quote.getCharStart());
            row.setCharEnd(quote.getCharEnd() == null ? 0 : quote.getCharEnd());
            row.setSortOrder(order);
            row.setCreatedAt(LocalDateTime.now(ZONE));
            findingEvidenceMapper.insert(row);
            order++;
        }
    }

    /** 多条引用优先。只有单条 evidence 时也写入。 */
    private static List<EvidenceDto> quotesOf(FindingItem finding) {
        // 跨文档发现已经放在 evidences。
        if (finding.getEvidences() != null && !finding.getEvidences().isEmpty()) {
            return finding.getEvidences();
        }
        // 普通发现只填了 evidence。
        if (finding.getEvidence() != null) {
            return List.of(finding.getEvidence());
        }
        return List.of();
    }

    @Override
    public List<RevisionItem> findRevisions(long reviewId) {
        return revisionMapper.findByReviewId(reviewId).stream().map(row -> {
            RevisionItem item = new RevisionItem();
            item.setRevisionId(row.getId());
            item.setFindingId(row.getFindingId());
            item.setAction(row.getAction());
            RevisionTargetDto target = new RevisionTargetDto();
            target.setType(row.getTargetType());
            target.setAnchorType(row.getAnchorType());
            target.setClauseId(row.getClauseId());
            target.setCharStart(row.getCharStart());
            target.setCharEnd(row.getCharEnd());
            target.setCharOffset(row.getCharOffset());
            target.setOriginalText(row.getOriginalText());
            item.setTarget(target);
            item.setNewText(row.getNewText());
            item.setAlternateText(row.getAlternateText());
            item.setDrafter(row.getDrafter());
            item.setFlags(revisionFlagMapper.findByRevisionId(row.getId()).stream()
                    .map(RevisionFlagEntity::getFlag).toList());
            return item;
        }).toList();
    }

    @Override
    public void saveRevision(long reviewId, RevisionItem revision) {
        ReviewEntity review = reviewMapper.findById(reviewId);
        DocumentEntity document = review == null ? null : documentMapper.findById(review.getDocumentId());
        RevisionTargetDto target = revision.getTarget();
        RevisionEntity entity = new RevisionEntity();
        entity.setId(revision.getRevisionId());
        entity.setReviewId(reviewId);
        entity.setFindingId(revision.getFindingId());
        entity.setDocumentId(document == null ? 0L : document.getId());
        entity.setDocumentSha256(document == null || document.getContentSha256() == null
                ? blankTo(document == null ? null : document.getFileSha256(), Digests.sha256Hex(""))
                : document.getContentSha256());
        entity.setAction(revision.getAction());
        entity.setTargetType(target == null || target.getType() == null
                ? RevisionTargetType.RANGE : target.getType());
        if (target != null) {
            entity.setClauseId(target.getClauseId());
            entity.setCharStart(target.getCharStart());
            entity.setCharEnd(target.getCharEnd());
            entity.setOriginalText(target.getOriginalText());
            entity.setAnchorType(target.getAnchorType());
            entity.setCharOffset(target.getCharOffset());
        }
        entity.setNewText(revision.getNewText() == null ? "" : revision.getNewText());
        entity.setAlternateText(revision.getAlternateText());
        entity.setDrafter(revision.getDrafter());
        entity.setCreatedAt(LocalDateTime.now(ZONE));
        revisionMapper.insert(entity);
        if (revision.getFlags() != null) {
            for (var flag : revision.getFlags()) {
                RevisionFlagEntity row = new RevisionFlagEntity();
                row.setRevisionId(entity.getId());
                row.setFlag(flag);
                row.setCreatedAt(entity.getCreatedAt());
                revisionFlagMapper.insert(row);
            }
        }
    }

    @Override
    public void saveSignoff(String reviewerId, SignOffResult signoff) {
        SignoffEntity entity = new SignoffEntity();
        entity.setId(signoff.getSignOffId());
        entity.setReviewId(signoff.getReviewId());
        entity.setReviewerId(blankTo(reviewerId, "system"));
        entity.setDecision(signoff.getOutcome() == SignOffOutcome.RETURNED
                ? SignOffDecision.RETURN : SignOffDecision.APPROVE);
        entity.setOutcome(signoff.getOutcome());
        entity.setComment("-");
        entity.setReviewPackageSha256(signoff.getReviewPackageSha256());
        entity.setAcknowledgeRedLines(signoff.getOutcome()
                == SignOffOutcome.APPROVED_WITH_ACKNOWLEDGED_RED_LINES);
        entity.setCreatedAt(toLocal(signoff.getSignedAt()));
        signoffMapper.insert(entity);
    }

    @Override
    public void saveExport(ExportDetail<?> export) {
        ReviewExportEntity entity = new ReviewExportEntity();
        entity.setId(export.getExportId());
        entity.setReviewId(export.getReviewId());
        entity.setExportType(export.getType());
        entity.setContentSha256(export.getContentSha256());
        String content = export.getContent() == null ? "" : String.valueOf(export.getContent());
        entity.setContentJson(content);
        entity.setContentText(content);
        entity.setCreatedAt(toLocal(export.getCreatedAt()));
        reviewExportMapper.insert(entity);
    }

    @Override
    public ExportDetail<?> findExport(long exportId) {
        ReviewExportEntity entity = reviewExportMapper.findById(exportId);
        if (entity == null) {
            return null;
        }
        ExportDetail<String> detail = new ExportDetail<>();
        detail.setExportId(entity.getId());
        detail.setReviewId(entity.getReviewId());
        detail.setType(entity.getExportType());
        detail.setContentSha256(entity.getContentSha256());
        detail.setContent(entity.getContentJson() == null ? entity.getContentText() : entity.getContentJson());
        detail.setCreatedAt(toInstant(entity.getCreatedAt()));
        return detail;
    }

    @Override
    public LegalBasisSnapshotDetail findLegalBasis(long snapshotId) {
        return toLegalBasis(legalBasisSnapshotMapper.findById(snapshotId));
    }

    @Override
    public List<LegalBasisSnapshotDetail> findLegalBases() {
        return legalBasisSnapshotMapper.findAll().stream().map(this::toLegalBasis).toList();
    }

    @Override
    public void saveLegalBasis(LegalBasisSnapshotDetail detail) {
        LegalBasisSnapshotEntity entity = new LegalBasisSnapshotEntity();
        entity.setId(detail.getSnapshotId());
        entity.setLawName(blankTo(detail.getDocumentName(), "-"));
        entity.setIssuingAuthority(blankTo(detail.getIssuingAuthority(), "-"));
        entity.setArticleRef(blankTo(detail.getArticleNumber(), "-"));
        entity.setArticleText(blankTo(detail.getOriginalText(), "-"));
        entity.setPublishDate(detail.getPromulgationDate() == null ? DEFAULT_DATE : detail.getPromulgationDate());
        entity.setEffectiveDate(detail.getEffectiveDate() == null ? DEFAULT_DATE : detail.getEffectiveDate());
        entity.setRepealDate(detail.getExpiryDate());
        entity.setSourceUrl(blankTo(detail.getSourceUrl(), "-"));
        entity.setVersionLabel(blankTo(detail.getVersionNo(), "-"));
        entity.setSourceVerification(detail.getSourceVerification());
        entity.setValidityStatus(detail.getValidityStatus());
        entity.setTemporalApplicability(detail.getTemporalApplicability());
        entity.setGovernanceStatus(detail.getStatus());
        entity.setContentSha256(detail.getContentSha256());
        entity.setExtraJson(writeJson(LegalBasisExtra.from(detail)));
        entity.setSupersedesSnapshotId(detail.getSupersedesSnapshotId());
        entity.setCreatedBy(blankTo(detail.getCreatedBy(), "system"));
        if (detail.getReviews() != null && !detail.getReviews().isEmpty()) {
            LegalBasisSnapshotDetail.ReviewRecord last = detail.getReviews().getLast();
            entity.setReviewedBy(last.getReviewerId());
            entity.setReviewedAt(toLocal(last.getReviewedAt()));
        }
        entity.setPublishedAt(toLocal(detail.getPublishedAt()));
        entity.setCreatedAt(toLocal(detail.getCreatedAt()));
        entity.setUpdatedAt(toLocal(detail.getUpdatedAt() == null ? detail.getCreatedAt() : detail.getUpdatedAt()));
        if (legalBasisSnapshotMapper.findById(entity.getId()) == null) {
            legalBasisSnapshotMapper.insert(entity);
        } else {
            legalBasisSnapshotMapper.update(entity);
        }
    }

    @Override
    public void saveLegalBasisReview(long snapshotId, LegalBasisSnapshotDetail.ReviewRecord record) {
        LegalBasisSnapshotEntity snapshot = legalBasisSnapshotMapper.findById(snapshotId);
        LegalBasisReviewRecordEntity entity = new LegalBasisReviewRecordEntity();
        entity.setId(nextId());
        entity.setSnapshotId(snapshotId);
        entity.setDecision(record.getDecision());
        entity.setComment(blankTo(record.getComment(), "-"));
        entity.setReviewerId(blankTo(record.getReviewerId(), "system"));
        entity.setExpectedContentSha256(snapshot == null ? Digests.sha256Hex("") : snapshot.getContentSha256());
        entity.setCreatedAt(toLocal(record.getReviewedAt()));
        legalBasisReviewRecordMapper.insert(entity);
    }

    private void saveSnapshot(ReviewDetail review) {
        ExecutionSnapshotDto snapshot = review.getExecutionSnapshot();
        if (snapshot == null) {
            return;
        }
        ExecutionSnapshotEntity entity = executionSnapshotMapper.findByReviewId(review.getReviewId());
        boolean insert = entity == null;
        if (insert) {
            entity = new ExecutionSnapshotEntity();
            entity.setId(nextId());
            entity.setReviewId(review.getReviewId());
            entity.setCreatedAt(LocalDateTime.now(ZONE));
        }
        PlaybookReference playbook = review.getPlaybook();
        entity.setPlaybookContentSha256(playbook == null || playbook.getContentSha256() == null
                ? Digests.sha256Hex("") : playbook.getContentSha256());
        entity.setCheckDefinitionSha256(blankTo(snapshot.getCheckDefinitionSha256(), Digests.sha256Hex("")));
        entity.setRuleEngineVersion(blankTo(snapshot.getRuleExecutorVersion(), "-"));
        entity.setAppBuildVersion(blankTo(snapshot.getApplicationBuild(), "-"));
        entity.setGitCommit(snapshot.getModelId());
        entity.setParserVersion(blankTo(snapshot.getDocxParserVersion(), "-"));
        entity.setSegmenterVersion(blankTo(snapshot.getSegmenterVersion(), "-"));
        entity.setOutputSchemaVersion(blankTo(snapshot.getOutputSchemaVersion(), "-"));
        if (insert) {
            executionSnapshotMapper.insert(entity);
        } else {
            executionSnapshotMapper.update(entity);
        }
    }

    private MatterDetail toMatter(MatterEntity entity) {
        if (entity == null) {
            return null;
        }
        MatterDetail detail = new MatterDetail();
        detail.setMatterId(entity.getId());
        detail.setTitle(entity.getTitle());
        detail.setContractType(entity.getContractType());
        detail.setStance(entity.getStance());
        detail.setPosture(entity.getPosture());
        detail.setLegalAsOfDate(entity.getLegalAsOfDate());
        detail.setCreatedAt(toInstant(entity.getCreatedAt()));
        detail.setCreatedBy(entity.getCreatedBy());
        return detail;
    }

    private PlaybookDetail toPlaybook(PlaybookEntity entity) {
        if (entity == null) {
            return null;
        }
        PlaybookDetail detail = new PlaybookDetail();
        detail.setId(entity.getId());
        detail.setPlaybookCode(entity.getPlaybookCode());
        detail.setVersion(entity.getVersion());
        detail.setContractType(entity.getContractType());
        detail.setStance(entity.getStance());
        detail.setPosture(entity.getPosture());
        detail.setStatus(entity.getStatus());
        detail.setContentSha256(entity.getContentSha256());
        detail.setCreatedBy(entity.getCreatedBy());
        detail.setCreatedAt(toInstant(entity.getCreatedAt()));
        detail.setUpdatedAt(toInstant(entity.getUpdatedAt()));
        detail.setPublishedAt(toInstant(entity.getPublishedAt()));
        PlaybookBody body = readJson(entity.getBodyJson(), PlaybookBody.class);
        if (body != null) {
            detail.setDisclaimer(body.getDisclaimer());
            detail.setRules(body.getRules() == null ? new ArrayList<>() : body.getRules());
            detail.setChecks(body.getChecks() == null ? new ArrayList<>() : body.getChecks());
        }
        return detail;
    }

    private ReviewDetail toReview(ReviewEntity entity) {
        if (entity == null) {
            return null;
        }
        ReviewDetail detail = new ReviewDetail();
        detail.setReviewId(entity.getId());
        detail.setMatterId(entity.getMatterId());
        detail.setDocumentId(entity.getDocumentId());
        detail.setStage(entity.getStage());
        detail.setComplete(entity.getStage() == ReviewStage.JUDGED
                || entity.getStage() == ReviewStage.REVISED
                || entity.getStage() == ReviewStage.SIGNED
                || entity.getStage() == ReviewStage.FAILED);
        detail.setRetryAfterMs(detail.isComplete() ? 0L : 1000L);
        detail.setReviewPackageSha256(entity.getReviewPackageSha256());
        detail.setCreatedAt(toInstant(entity.getCreatedAt()));
        detail.setUpdatedAt(toInstant(entity.getUpdatedAt()));
        PlaybookReference reference = new PlaybookReference();
        reference.setId(entity.getPlaybookId());
        reference.setPlaybookCode(entity.getPlaybookCode());
        reference.setVersion(entity.getPlaybookVersion());
        PlaybookEntity playbook = playbookMapper.findById(entity.getPlaybookId());
        if (playbook != null) {
            reference.setContentSha256(playbook.getContentSha256());
        }
        detail.setPlaybook(reference);
        if (entity.getFailureCode() != null) {
            ReviewFailure failure = new ReviewFailure();
            failure.setInternalReasonCode(entity.getFailureCode());
            failure.setMessage(entity.getFailureMessage());
            failure.setFailedStage(entity.getFailedStage());
            detail.setFailure(failure);
        }
        ExecutionSnapshotEntity snapshot = executionSnapshotMapper.findByReviewId(entity.getId());
        if (snapshot != null) {
            ExecutionSnapshotDto dto = new ExecutionSnapshotDto();
            dto.setApplicationBuild(snapshot.getAppBuildVersion());
            dto.setRuleExecutorVersion(snapshot.getRuleEngineVersion());
            dto.setDocxParserVersion(snapshot.getParserVersion());
            dto.setSegmenterVersion(snapshot.getSegmenterVersion());
            dto.setOutputSchemaVersion(snapshot.getOutputSchemaVersion());
            dto.setModelId(snapshot.getGitCommit());
            dto.setCheckDefinitionSha256(snapshot.getCheckDefinitionSha256());
            detail.setExecutionSnapshot(dto);
        }
        List<FindingItem> findings = findFindings(entity.getId());
        detail.setRedLineOpen(findings.stream().anyMatch(FindingItem::isRedLine));
        ReviewCounts counts = new ReviewCounts();
        counts.setChecks(checkExecutionMapper.findByReviewId(entity.getId()).size());
        counts.setRisks((int) findings.stream().filter(f -> f.getStatus() == CheckStatus.RISK).count());
        counts.setRedLines((int) findings.stream().filter(FindingItem::isRedLine).count());
        counts.setInsufficientEvidence(0);
        detail.setCounts(counts);
        return detail;
    }

    private LegalBasisSnapshotDetail toLegalBasis(LegalBasisSnapshotEntity entity) {
        if (entity == null) {
            return null;
        }
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(entity.getId());
        detail.setDocumentName(entity.getLawName());
        detail.setIssuingAuthority(dashToNull(entity.getIssuingAuthority()));
        detail.setArticleNumber(dashToNull(entity.getArticleRef()));
        detail.setOriginalText(dashToNull(entity.getArticleText()));
        detail.setPromulgationDate(entity.getPublishDate());
        detail.setEffectiveDate(entity.getEffectiveDate());
        detail.setExpiryDate(entity.getRepealDate());
        detail.setSourceUrl(dashToNull(entity.getSourceUrl()));
        detail.setVersionNo(dashToNull(entity.getVersionLabel()));
        detail.setSourceVerification(entity.getSourceVerification());
        detail.setValidityStatus(entity.getValidityStatus());
        detail.setTemporalApplicability(entity.getTemporalApplicability());
        detail.setStatus(entity.getGovernanceStatus());
        detail.setContentSha256(entity.getContentSha256());
        detail.setSupersedesSnapshotId(entity.getSupersedesSnapshotId());
        detail.setCreatedBy(entity.getCreatedBy());
        detail.setCreatedAt(toInstant(entity.getCreatedAt()));
        detail.setUpdatedAt(toInstant(entity.getUpdatedAt()));
        detail.setPublishedAt(toInstant(entity.getPublishedAt()));
        LegalBasisExtra extra = readJson(entity.getExtraJson(), LegalBasisExtra.class);
        if (extra != null) {
            extra.applyTo(detail);
        }
        List<LegalBasisSnapshotDetail.ReviewRecord> reviews = legalBasisReviewRecordMapper
                .findBySnapshotId(entity.getId()).stream().map(row -> {
                    LegalBasisSnapshotDetail.ReviewRecord record = new LegalBasisSnapshotDetail.ReviewRecord();
                    record.setReviewerId(row.getReviewerId());
                    record.setDecision(row.getDecision());
                    record.setComment(dashToNull(row.getComment()));
                    record.setReviewedAt(toInstant(row.getCreatedAt()));
                    return record;
                }).toList();
        detail.setReviews(new ArrayList<>(reviews));
        return detail;
    }

    private SourceAnchorDto toAnchor(SourceAnchorEntity entity) {
        SourceAnchorDto dto = new SourceAnchorDto();
        dto.setAnchorId(entity.getId());
        dto.setDocumentPart(entity.getDocumentPart());
        dto.setSourceUnitCode(entity.getSourceUnitCode());
        dto.setRunStart(entity.getRunStart());
        dto.setRunEnd(entity.getRunEnd());
        dto.setSourceText(entity.getSourceText());
        dto.setCanonicalStart(entity.getCanonicalStart());
        dto.setCanonicalEnd(entity.getCanonicalEnd());
        dto.setIncludedInReview(Boolean.TRUE.equals(entity.getIncludedInReview()));
        dto.setExclusionReason(entity.getExclusionReason());
        return dto;
    }

    private PlaybookDetail playbookOf(long reviewId) {
        ReviewEntity review = reviewMapper.findById(reviewId);
        if (review == null) {
            return null;
        }
        return toPlaybook(playbookMapper.findById(review.getPlaybookId()));
    }

    private static boolean requiredOf(PlaybookDetail playbook, String checkCode) {
        if (playbook == null || playbook.getRules() == null) {
            return true;
        }
        return playbook.getRules().stream()
                .filter(rule -> rule.getCheckCode().equals(checkCode))
                .findFirst()
                .map(CheckDefinitionDto::isRequired)
                .orElse(true);
    }

    private static PlaybookBody toBody(PlaybookDetail playbook) {
        PlaybookBody body = new PlaybookBody();
        body.setDisclaimer(playbook.getDisclaimer());
        body.setRules(playbook.getRules());
        body.setChecks(playbook.getChecks());
        return body;
    }

    private String writeJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("无法序列化持久化 JSON", e);
        }
    }

    private <T> T readJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("无法反序列化持久化 JSON", e);
        }
    }

    private static String heading(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 500 ? text : text.substring(0, 500);
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String dashToNull(String value) {
        return "-".equals(value) ? null : value;
    }

    private static int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    private static LocalDateTime toLocal(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZONE);
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.atZone(ZONE).toInstant();
    }

    static final class LegalBasisExtra {
        public String paragraphNumber;
        public String itemNumber;
        public String retirementReason;
        public Instant retiredAt;
        public Instant verifiedAt;

        static LegalBasisExtra from(LegalBasisSnapshotDetail detail) {
            LegalBasisExtra extra = new LegalBasisExtra();
            extra.paragraphNumber = detail.getParagraphNumber();
            extra.itemNumber = detail.getItemNumber();
            extra.retirementReason = detail.getRetirementReason();
            extra.retiredAt = detail.getRetiredAt();
            extra.verifiedAt = detail.getVerifiedAt();
            return extra;
        }

        void applyTo(LegalBasisSnapshotDetail detail) {
            detail.setParagraphNumber(paragraphNumber);
            detail.setItemNumber(itemNumber);
            detail.setRetirementReason(retirementReason);
            detail.setRetiredAt(retiredAt);
            detail.setVerifiedAt(verifiedAt);
        }
    }
}
