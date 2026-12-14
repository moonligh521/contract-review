package com.moonligh.contract.store;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.moonligh.contract.api.enums.ContractType;
import com.moonligh.contract.api.enums.PlaybookStatus;
import com.moonligh.contract.api.enums.Posture;
import com.moonligh.contract.api.enums.Stance;
import com.moonligh.contract.api.jackson.CodeEnumModule;
import com.moonligh.contract.api.playbook.CheckDefinitionDto;
import com.moonligh.contract.api.playbook.PlaybookDetail;
import com.moonligh.contract.persistence.entity.PlaybookEntity;
import com.moonligh.contract.persistence.mapper.CheckCoverageMapper;
import com.moonligh.contract.persistence.mapper.CheckExecutionMapper;
import com.moonligh.contract.persistence.mapper.ClauseMapper;
import com.moonligh.contract.persistence.mapper.DocumentMapper;
import com.moonligh.contract.persistence.mapper.ExecutionSnapshotMapper;
import com.moonligh.contract.persistence.mapper.FindingMapper;
import com.moonligh.contract.persistence.mapper.IdAllocMapper;
import com.moonligh.contract.persistence.mapper.LegalBasisReviewRecordMapper;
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

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MybatisContractStoreTest {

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
    @Mock private RevisionMapper revisionMapper;
    @Mock private RevisionFlagMapper revisionFlagMapper;
    @Mock private SignoffMapper signoffMapper;
    @Mock private ReviewExportMapper reviewExportMapper;
    @Mock private LegalBasisSnapshotMapper legalBasisSnapshotMapper;
    @Mock private LegalBasisReviewRecordMapper legalBasisReviewRecordMapper;

    private MybatisContractStore store;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .registerModule(new CodeEnumModule());
        store = new MybatisContractStore(idAllocMapper, matterMapper, documentMapper, sourceAnchorMapper,
                clauseMapper, playbookMapper, reviewMapper, executionSnapshotMapper, checkExecutionMapper,
                checkCoverageMapper, findingMapper, revisionMapper, revisionFlagMapper, signoffMapper,
                reviewExportMapper, legalBasisSnapshotMapper, legalBasisReviewRecordMapper, mapper);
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
}
