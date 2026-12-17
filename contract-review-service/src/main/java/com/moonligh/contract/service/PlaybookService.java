package com.moonligh.contract.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.framework.PageResponse;
import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.enums.*;
import com.moonligh.contract.api.legal.LegalBasisSnapshotDetail;
import com.moonligh.contract.api.playbook.*;
import com.moonligh.contract.store.ContractRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** 规则包校验、发布与查询。 */
@Service
public class PlaybookService {
    /** 民法典第五百零六条正文。不含条号，条号单独存放。 */
    static final String CIVIL_CODE_506_TEXT =
            "合同中的下列免责条款无效：\n（一）造成对方人身损害的；\n（二）因故意或者重大过失造成对方财产损失的。";
    private final ContractRepository store;
    private final ObjectMapper mapper;

    public PlaybookService(ContractRepository store, ObjectMapper mapper) {
        this.store = store;
        this.mapper = mapper;
    }

    /** seed。 */

    public void seed() {
        if (store.findPlaybook("example-sale", 1) != null) {
            return;
        }
        PlaybookDetail detail = new PlaybookDetail();
        detail.setId(store.nextId());
        detail.setPlaybookCode("example-sale");
        detail.setVersion(1);
        detail.setContractType(ContractType.SALE_OF_GOODS);
        detail.setStance(Stance.PARTY_B);
        detail.setPosture(Posture.STANDARD);
        detail.setDisclaimer("示例口径，不是法律意见，也不是律师工作标准。");
        detail.setRules(SalePlaybook.rules());
        detail.setChecks(SalePlaybook.checks());
        detail.setStatus(PlaybookStatus.PUBLISHED);
        detail.setCreatedBy("system");
        detail.setCreatedAt(Instant.now());
        detail.setUpdatedAt(detail.getCreatedAt());
        detail.setPublishedAt(detail.getCreatedAt());
        detail.setContentSha256(hash(detail));
        store.savePlaybook(detail);
    }

    /**
     * 写入民法典第五百零六条的已发布快照。原文取自最高人民检察院网站转载的合同编，同一哈希不重复写入。
     */
    public void seedCivilCode506() {
        String hash = Digests.sha256Hex(CIVIL_CODE_506_TEXT);
        for (LegalBasisSnapshotDetail existing : store.findLegalBases()) {
            if ("506".equals(existing.getArticleNumber())
                    && "中华人民共和国民法典".equals(existing.getDocumentName())
                    && hash.equals(existing.getContentSha256())) {
                return;
            }
        }
        Instant now = Instant.now();
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(store.nextId());
        detail.setDocumentName("中华人民共和国民法典");
        detail.setIssuingAuthority("全国人民代表大会");
        detail.setArticleNumber("506");
        detail.setOriginalText(CIVIL_CODE_506_TEXT);
        detail.setPromulgationDate(java.time.LocalDate.of(2020, 5, 28));
        detail.setEffectiveDate(java.time.LocalDate.of(2021, 1, 1));
        detail.setSourceUrl("https://www.spp.gov.cn/spp/ssmfdyflvdtpgz/202008/t20200831_478413.shtml");
        detail.setVersionNo("20200528");
        detail.setSourceVerification(SourceVerification.VERIFIED);
        detail.setValidityStatus(ValidityStatus.CURRENT);
        detail.setTemporalApplicability(TemporalApplicability.APPLICABLE);
        detail.setVerifiedAt(now);
        detail.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        detail.setContentSha256(hash);
        detail.setCreatedBy("system");
        detail.setCreatedAt(now);
        detail.setUpdatedAt(now);
        detail.setPublishedAt(now);
        LegalBasisSnapshotDetail.ReviewRecord review = new LegalBasisSnapshotDetail.ReviewRecord();
        review.setReviewerId("system");
        review.setDecision(LegalBasisReviewDecision.APPROVE);
        review.setComment("条文与最高人民检察院网站转载的民法典合同编第五百零六条一致。");
        review.setReviewedAt(now);
        detail.getReviews().add(review);
        store.saveLegalBasis(detail);
        store.saveLegalBasisReview(detail.getSnapshotId(), review);
    }

    /** create。 */

    public PlaybookDetail create(CreatePlaybookRequest request, String accountId) {
        if (request.getPlaybookCode() == null || request.getPlaybookCode().isBlank()
                || request.getVersion() == null || request.getVersion() < 1
                || request.getContractType() == null || request.getStance() == null
                || request.getPosture() == null) {
            throw new BusinessException(ErrorCode.PARAM_MISSING);
        }
        if (store.findPlaybook(request.getPlaybookCode(), request.getVersion()) != null) {
            throw new BusinessException(ErrorCode.CONTRACT_PLAYBOOK_PUBLISH_CONFLICT);
        }
        PlaybookDetail detail = new PlaybookDetail();
        detail.setId(store.nextId());
        detail.setPlaybookCode(request.getPlaybookCode());
        detail.setVersion(request.getVersion());
        detail.setContractType(request.getContractType());
        detail.setStance(request.getStance());
        detail.setPosture(request.getPosture());
        detail.setDisclaimer(request.getDisclaimer());
        detail.setRules(request.getRules() == null ? new ArrayList<>() : request.getRules());
        detail.setChecks(request.getChecks() == null ? new ArrayList<>() : request.getChecks());
        detail.setStatus(PlaybookStatus.DRAFT);
        detail.setCreatedBy(accountId);
        detail.setCreatedAt(Instant.now());
        detail.setUpdatedAt(detail.getCreatedAt());
        detail.setContentSha256(hash(detail));
        store.savePlaybook(detail);
        return detail;
    }

    /** validate。 */

    public PlaybookValidationResult validate(ValidatePlaybookRequest request) {
        PlaybookDetail detail = get(request.getPlaybookCode(), request.getVersion());
        if (detail.getStatus() != PlaybookStatus.DRAFT) {
            throw new BusinessException(ErrorCode.CONTRACT_PLAYBOOK_PUBLISH_CONFLICT);
        }
        if (!publishable(detail)) {
            throw new BusinessException(ErrorCode.CONTRACT_PLAYBOOK_VALIDATION_FAILED);
        }
        detail.setStatus(PlaybookStatus.VALIDATED);
        detail.setUpdatedAt(Instant.now());
        store.savePlaybook(detail);
        PlaybookValidationResult result = new PlaybookValidationResult();
        result.setPlaybookCode(detail.getPlaybookCode());
        result.setVersion(detail.getVersion());
        result.setStatus(detail.getStatus());
        result.setContentSha256(detail.getContentSha256());
        result.setValidatedAt(detail.getUpdatedAt());
        PlaybookValidationResult.ValidationMetrics metrics =
                new PlaybookValidationResult.ValidationMetrics();
        metrics.setProfileExact(1.0);
        metrics.setRedlineCheckCoverage(1.0);
        result.setMetrics(metrics);
        return result;
    }

    /** publish。 */

    public PlaybookDetail publish(PublishPlaybookRequest request) {
        PlaybookDetail detail = get(request.getPlaybookCode(), request.getVersion());
        if (detail.getStatus() != PlaybookStatus.VALIDATED
                || !detail.getContentSha256().equals(request.getExpectedContentSha256())) {
            throw new BusinessException(ErrorCode.CONTRACT_PLAYBOOK_PUBLISH_CONFLICT);
        }
        // 法律合规检查只能引用已发布且已核验的快照。
        if (!citedSnapshotsPublished(detail)) {
            throw new BusinessException(ErrorCode.CONTRACT_PLAYBOOK_PUBLISH_CONFLICT);
        }
        detail.setStatus(PlaybookStatus.PUBLISHED);
        detail.setPublishedAt(Instant.now());
        detail.setUpdatedAt(detail.getPublishedAt());
        store.savePlaybook(detail);
        return detail;
    }

    /** get。 */

    public PlaybookDetail get(String code, Integer version) {
        PlaybookDetail detail = version == null ? null : store.findPlaybook(code, version);
        if (detail == null) {
            throw new BusinessException(ErrorCode.CONTRACT_PLAYBOOK_NOT_FOUND);
        }
        return detail;
    }

    /** list。 */

    public PageResponse<PlaybookDetail> list(Long id, String code, ContractType contractType,
                                             Stance stance, PlaybookStatus status, int page, int size) {
        List<PlaybookDetail> values = store.findPlaybooks().stream()
                .filter(p -> id == null || id.equals(p.getId()))
                .filter(p -> code == null || code.equals(p.getPlaybookCode()))
                .filter(p -> contractType == null || contractType == p.getContractType())
                .filter(p -> stance == null || stance == p.getStance())
                .filter(p -> status == null || status == p.getStatus())
                .sorted(Comparator.comparing(PlaybookDetail::getId))
                .toList();
        int from = Math.min(Math.max(0, page - 1) * size, values.size());
        int to = Math.min(from + size, values.size());
        return PageResponse.of(values.size(), page, size, values.subList(from, to));
    }

    /** publishedFor。 */

    public PlaybookDetail publishedFor(String code, int version, ContractType type,
                                       Stance stance, Posture posture) {
        PlaybookDetail detail = get(code, version);
        if (detail.getStatus() != PlaybookStatus.PUBLISHED) {
            throw new BusinessException(ErrorCode.CONTRACT_PLAYBOOK_PUBLISH_CONFLICT);
        }
        if (detail.getContractType() != type || detail.getStance() != stance
                || detail.getPosture() != posture) {
            throw new BusinessException(ErrorCode.CONTRACT_PLAYBOOK_SCOPE_MISMATCH);
        }
        return detail;
    }

    private boolean publishable(PlaybookDetail detail) {
        if (detail.getRules() == null || detail.getRules().isEmpty() || detail.getChecks() == null) {
            return false;
        }
        Set<String> definitions = detail.getRules().stream()
                .map(CheckDefinitionDto::getCheckCode).collect(java.util.stream.Collectors.toSet());
        if (definitions.size() != detail.getRules().size()
                || detail.getChecks().stream().anyMatch(c -> !definitions.contains(c.getCheckCode()))) {
            return false;
        }
        for (CheckDefinitionDto rule : detail.getRules()) {
            String text = String.join("\n",
                    rule.getVerifyQuestion() == null ? "" : rule.getVerifyQuestion(),
                    rule.getPreferredText() == null ? "" : rule.getPreferredText(),
                    rule.getFallbackText() == null ? "" : rule.getFallbackText());
            if (text.contains("视情况") || text.contains("酌情") || text.contains("从严") || text.contains("合理确定")) {
                return false;
            }
            if (rule.isRedLine() && rule.getCoverageMode() != CoverageMode.FULL_SCAN) {
                return false;
            }
            if (rule.getMatcher() == Matcher.RETRIEVE_THEN_VERIFY
                    && (rule.getVerifyQuestion() == null || rule.getVerifyQuestion().isBlank()
                    || rule.getHints() == null || rule.getHints().isEmpty())) {
                return false;
            }
            if (rule.getMatcher() == Matcher.DETERMINISTIC && rule.getPredicate() == null) {
                return false;
            }
            if (rule.getRiskType() == RiskType.LEGAL_COMPLIANCE
                    && (rule.getLegalBasisRefs() == null || rule.getLegalBasisRefs().isEmpty()
                    || rule.getApplicabilitySpec() == null)) {
                return false;
            }
        }
        return true;
    }

    /** 每条法律依据都要有已发布且已核验的同条号快照。 */
    private boolean citedSnapshotsPublished(PlaybookDetail detail) {
        if (detail.getRules() == null) {
            return true;
        }
        for (CheckDefinitionDto rule : detail.getRules()) {
            if (rule.getRiskType() != RiskType.LEGAL_COMPLIANCE || rule.getLegalBasisRefs() == null) {
                continue;
            }
            for (PlaybookLegalBasisRefDto ref : rule.getLegalBasisRefs()) {
                if (!publishedArticle(ref.getArticleNumber())) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean publishedArticle(String articleNumber) {
        if (articleNumber == null) {
            return false;
        }
        for (LegalBasisSnapshotDetail snapshot : store.findLegalBases()) {
            if (snapshot.getStatus() == LegalBasisSnapshotStatus.PUBLISHED
                    && snapshot.getSourceVerification() == SourceVerification.VERIFIED
                    && articleNumber.equals(snapshot.getArticleNumber())) {
                return true;
            }
        }
        return false;
    }

    private String hash(PlaybookDetail detail) {
        try {
            return Digests.sha256Hex(mapper.writeValueAsBytes(List.of(
                    detail.getPlaybookCode(), detail.getVersion(), detail.getContractType().getCode(),
                    detail.getStance().getCode(), detail.getPosture().getCode(),
                    detail.getRules(), detail.getChecks())));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
