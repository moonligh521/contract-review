package com.moonligh.contract.store;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.CheckStatus;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.FindingAction;
import com.moonligh.contract.api.enums.FindingKind;
import com.moonligh.contract.api.enums.ParseStatus;
import com.moonligh.contract.api.enums.PlaybookStatus;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.RiskType;
import com.moonligh.contract.api.enums.SegmentMode;
import com.moonligh.contract.api.enums.Severity;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.review.EvidenceDto;
import com.moonligh.contract.api.review.FindingItem;
import com.moonligh.contract.persistence.entity.FindingEntity;
import com.moonligh.contract.persistence.entity.FindingEvidenceEntity;
import com.moonligh.contract.persistence.mapper.FindingEvidenceMapper;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.playbook.PlaybookDetail;
import com.moonligh.contract.persistence.entity.DocumentEntity;
import com.moonligh.contract.persistence.entity.PlaybookEntity;
import com.moonligh.contract.store.ContractRepository.StoredDocument;
import com.moonligh.contract.persistence.mapper.CheckCoverageMapper;
import com.moonligh.contract.persistence.mapper.CheckExecutionMapper;
import com.moonligh.contract.persistence.mapper.ClauseMapper;
import com.moonligh.contract.persistence.mapper.DocumentMapper;
import com.moonligh.contract.persistence.mapper.ExecutionSnapshotMapper;
import com.moonligh.contract.persistence.mapper.FindingMapper;
import com.moonligh.contract.persistence.mapper.IdAllocMapper;
import com.moonligh.contract.persistence.mapper.LegalBasisReviewRecordMapper;
import com.moonligh.contract.persistence.mapper.MapperCellMapper;
import com.moonligh.contract.persistence.mapper.LegalBasisSnapshotMapper;
import com.moonligh.contract.persistence.mapper.MatterMapper;
import com.moonligh.contract.persistence.mapper.PlaybookMapper;
import com.moonligh.contract.persistence.mapper.ReviewExportMapper;
import com.moonligh.contract.persistence.mapper.ReviewMapper;
import com.moonligh.contract.persistence.mapper.RevisionFlagMapper;
import com.moonligh.contract.persistence.mapper.RevisionMapper;
import com.moonligh.contract.persistence.mapper.SignoffMapper;
import com.moonligh.contract.persistence.mapper.SourceAnchorMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MybatisContractStoreTest {

    private static final String DATA_KEY = "0123456789abcdef0123456789abcdef";

    @Mock private IdAllocMapper idAllocMapper;
    @Mock private MatterMapper matterMapper;
    @Mock private DocumentMapper documentMapper;
    @Mock private SourceAnchorMapper sourceAnchorMapper;
    @Mock private ClauseMapper clauseMapper;
    @Mock private PlaybookMapper playbookMapper;
    @Mock private ReviewMapper reviewMapper;
    @Mock private ExecutionSnapshotMapper executionSnapshotMapper;
    @Mock private CheckExecutionMapper checkExecutionMapper;
    @Mock private CheckCoverageMapper checkCoverageMapper;
    @Mock private FindingMapper findingMapper;
    @Mock private FindingEvidenceMapper findingEvidenceMapper;
    @Mock private RevisionMapper revisionMapper;
    @Mock private RevisionFlagMapper revisionFlagMapper;
    @Mock private SignoffMapper signoffMapper;
    @Mock private ReviewExportMapper reviewExportMapper;
    @Mock private LegalBasisSnapshotMapper legalBasisSnapshotMapper;
    @Mock private LegalBasisReviewRecordMapper legalBasisReviewRecordMapper;
    @Mock private MapperCellMapper cellMapper;
    @Mock private com.moonligh.contract.persistence.mapper.ReviewStepMapper reviewStepMapper;
    @Mock private com.moonligh.contract.persistence.mapper.ReviewJobMapper reviewJobMapper;

    private MybatisContractStore store;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .registerModule(new CodeEnumModule());
        store = new MybatisContractStore(idAllocMapper, matterMapper, documentMapper, sourceAnchorMapper,
                clauseMapper, playbookMapper, reviewMapper, executionSnapshotMapper, checkExecutionMapper,
                checkCoverageMapper, findingMapper, findingEvidenceMapper, revisionMapper, revisionFlagMapper, signoffMapper,
                reviewExportMapper, legalBasisSnapshotMapper, legalBasisReviewRecordMapper, cellMapper,
                reviewStepMapper, reviewJobMapper, mapper, DATA_KEY);
    }

    @Test
    void nextIdUsesPersistentAllocator() {
        AtomicLong current = new AtomicLong(1000);
        when(idAllocMapper.lastInsertId()).thenAnswer(invocation -> current.incrementAndGet());
        assertEquals(1001L, store.nextId());
        verify(idAllocMapper).ensureRow();
        verify(idAllocMapper).increment();
    }

    @Test
    void playbookBodyRoundTripsThroughJson() {
        PlaybookDetail detail = new PlaybookDetail();
        detail.setId(7L);
        detail.setPlaybookCode("example-sale");
        detail.setVersion(1);
        detail.setContractType(ContractType.SALE_OF_GOODS);
        detail.setStance(Stance.PARTY_B);
        detail.setPosture(Posture.STANDARD);
        detail.setDisclaimer("第一轮确定性示例规则包");
        detail.setStatus(PlaybookStatus.PUBLISHED);
        detail.setContentSha256("a".repeat(64));
        detail.setCreatedBy("system");
        detail.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        detail.setUpdatedAt(detail.getCreatedAt());
        CheckDefinitionDto rule = new CheckDefinitionDto();
        rule.setCheckCode("payment-days");
        detail.setRules(List.of(rule));
        when(playbookMapper.findById(7L)).thenReturn(null);

        store.savePlaybook(detail);

        ArgumentCaptor<PlaybookEntity> captor = ArgumentCaptor.forClass(PlaybookEntity.class);
        verify(playbookMapper).insert(captor.capture());
        PlaybookEntity stored = captor.getValue();
        assertEquals("example-sale", stored.getPlaybookCode());
        assertNotNull(stored.getBodyJson());
        when(playbookMapper.findByCodeVersion("example-sale", 1)).thenReturn(stored);

        PlaybookDetail loaded = store.findPlaybook("example-sale", 1);
        assertEquals("第一轮确定性示例规则包", loaded.getDisclaimer());
        assertEquals("payment-days", loaded.getRules().getFirst().getCheckCode());
        assertEquals(PlaybookStatus.PUBLISHED, loaded.getStatus());
    }

    @Test
    void fileHashStaysRawBytesWhenContentHashIsCanonical() {
        byte[] raw = "第一条 付款\r\n\r\n三十日内支付货款。".getBytes(StandardCharsets.UTF_8);
        String canonical = "第一条 付款\n\n三十日内支付货款。";
        String contentHash = Digests.sha256Hex(canonical.getBytes(StandardCharsets.UTF_8));
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(41L);
        upload.setMatterId(7L);
        upload.setRole(DocumentRole.MAIN);
        upload.setFileName("sale.txt");
        upload.setMediaType("text/plain");
        upload.setContentSha256(contentHash);
        upload.setParseStatus(ParseStatus.READY);
        upload.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        DocumentDetail detail = new DocumentDetail();
        detail.setContentSha256(contentHash);
        detail.setSegmentMode(SegmentMode.PARAGRAPH_FALLBACK);
        when(sourceAnchorMapper.findByDocumentId(anyLong())).thenReturn(List.of());

        store.saveDocument(new StoredDocument(upload, detail, raw, canonical, List.of()));

        ArgumentCaptor<DocumentEntity> captor = ArgumentCaptor.forClass(DocumentEntity.class);
        verify(documentMapper).insert(captor.capture());
        DocumentEntity stored = captor.getValue();
        assertEquals(Digests.sha256Hex(raw), stored.getFileSha256());
        assertEquals(contentHash, stored.getContentSha256());
        assertNotEquals(stored.getFileSha256(), stored.getContentSha256());
    }

    @Test
    void storedBytesAreNotTheUploadPlaintext() {
        byte[] raw = "第一条 付款。".getBytes(StandardCharsets.UTF_8);
        String canonical = "第一条 付款。";
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(41L);
        upload.setMatterId(7L);
        upload.setRole(DocumentRole.MAIN);
        upload.setFileName("sale.txt");
        upload.setMediaType("text/plain");
        upload.setContentSha256(Digests.sha256Hex(canonical.getBytes(StandardCharsets.UTF_8)));
        upload.setParseStatus(ParseStatus.READY);
        upload.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        DocumentDetail detail = new DocumentDetail();
        detail.setContentSha256(upload.getContentSha256());
        detail.setSegmentMode(SegmentMode.PARAGRAPH_FALLBACK);
        when(documentMapper.findById(41L)).thenReturn(null);
        when(sourceAnchorMapper.findByDocumentId(anyLong())).thenReturn(List.of());

        store.saveDocument(new StoredDocument(upload, detail, raw, canonical, List.of()));

        ArgumentCaptor<DocumentEntity> captor = ArgumentCaptor.forClass(DocumentEntity.class);
        verify(documentMapper).insert(captor.capture());
        DocumentEntity stored = captor.getValue();
        assertFalse(Arrays.equals(raw, stored.getOriginalBytes()));
        assertNotEquals(canonical, stored.getCanonicalText());

        when(documentMapper.findById(41L)).thenReturn(stored);
        when(documentMapper.findOriginalBytes(41L)).thenReturn(stored.getOriginalBytes());
        when(clauseMapper.findByDocumentId(41L)).thenReturn(List.of());
        assertArrayEquals(raw, store.findOriginalBytes(41L));
        assertEquals(canonical, store.findDocument(41L).canonicalText());
    }

    @Test
    void missingDataKeyDoesNotStorePlaintext() {
        MybatisContractStore locked = new MybatisContractStore(idAllocMapper, matterMapper, documentMapper,
                sourceAnchorMapper, clauseMapper, playbookMapper, reviewMapper, executionSnapshotMapper,
                checkExecutionMapper, checkCoverageMapper, findingMapper, findingEvidenceMapper, revisionMapper,
                revisionFlagMapper, signoffMapper, reviewExportMapper, legalBasisSnapshotMapper,
                legalBasisReviewRecordMapper, cellMapper, reviewStepMapper, reviewJobMapper,
                new ObjectMapper(), "");
        byte[] raw = "第一条 付款。".getBytes(StandardCharsets.UTF_8);
        DocumentUpload upload = new DocumentUpload();
        upload.setDocumentId(42L);
        upload.setMatterId(7L);
        upload.setRole(DocumentRole.MAIN);
        upload.setFileName("sale.txt");
        upload.setMediaType("text/plain");
        upload.setParseStatus(ParseStatus.READY);
        upload.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        DocumentDetail detail = new DocumentDetail();
        detail.setSegmentMode(SegmentMode.PARAGRAPH_FALLBACK);
        clearInvocations(documentMapper);
        assertThrows(IllegalStateException.class,
                () -> locked.saveDocument(new StoredDocument(upload, detail, raw, "第一条 付款。", List.of())));
        verify(documentMapper, never()).insert(any());
    }

    @Test
    void twoQuotesRoundTripWithTheSameSpans() {
        List<FindingEntity> findings = new ArrayList<>();
        List<FindingEvidenceEntity> evidences = new ArrayList<>();
        when(findingMapper.insert(any())).thenAnswer(invocation -> {
            findings.add(invocation.getArgument(0));
            return 1;
        });
        when(findingMapper.findByReviewId(1L)).thenAnswer(invocation -> List.copyOf(findings));
        when(findingEvidenceMapper.insert(any())).thenAnswer(invocation -> {
            evidences.add(invocation.getArgument(0));
            return 1;
        });
        when(findingEvidenceMapper.findByFindingId(9L)).thenAnswer(invocation -> List.copyOf(evidences));

        FindingItem finding = new FindingItem();
        finding.setFindingId(9L);
        finding.setCheckCode("cross-price");
        finding.setFindingKind(FindingKind.ABSENCE);
        finding.setRiskType(RiskType.COMMERCIAL);
        finding.setStatus(CheckStatus.RISK);
        finding.setSeverity(Severity.HIGH);
        finding.setAction(FindingAction.COMMENT);
        finding.setClauseId(3L);
        finding.setEvidences(List.of(quote("价款为一百元", 0, 6), quote("价款为二百元", 10, 16)));
        finding.setEvidence(finding.getEvidences().getFirst());

        store.saveFinding(1L, 2L, finding);

        FindingItem loaded = store.findFindings(1L).getFirst();
        assertEquals(CheckStatus.RISK, loaded.getStatus());
        assertEquals("cross-price", loaded.getCheckCode());
        assertEquals(3L, loaded.getClauseId());
        assertEquals(2, loaded.getEvidences().size());
        assertEquals("价款为一百元", loaded.getEvidences().get(0).getQuote());
        assertEquals(0, loaded.getEvidences().get(0).getCharStart());
        assertEquals(6, loaded.getEvidences().get(0).getCharEnd());
        assertEquals("价款为二百元", loaded.getEvidences().get(1).getQuote());
        assertEquals(10, loaded.getEvidences().get(1).getCharStart());
        assertEquals(16, loaded.getEvidences().get(1).getCharEnd());
        assertEquals("价款为一百元", loaded.getEvidence().getQuote());
    }

    @Test
    void findingWithoutQuotesInsertsNoEvidence() {
        List<FindingEntity> findings = new ArrayList<>();
        when(findingMapper.insert(any())).thenAnswer(invocation -> {
            findings.add(invocation.getArgument(0));
            return 1;
        });
        when(findingMapper.findByReviewId(1L)).thenAnswer(invocation -> List.copyOf(findings));

        FindingItem finding = new FindingItem();
        finding.setFindingId(9L);
        finding.setCheckCode("cross-price");
        finding.setStatus(CheckStatus.RISK);
        finding.setClauseId(3L);
        store.saveFinding(1L, 2L, finding);

        verify(findingEvidenceMapper, never()).insert(any());
        FindingItem loaded = store.findFindings(1L).getFirst();
        assertEquals(CheckStatus.RISK, loaded.getStatus());
        assertEquals("cross-price", loaded.getCheckCode());
        assertEquals(3L, loaded.getClauseId());
        assertTrue(loaded.getEvidences().isEmpty());
        assertNull(loaded.getEvidence());
    }

    private static EvidenceDto quote(String text, int start, int end) {
        EvidenceDto evidence = new EvidenceDto();
        evidence.setQuote(text);
        evidence.setCharStart(start);
        evidence.setCharEnd(end);
        return evidence;
    }
}
