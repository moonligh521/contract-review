package com.moonligh.contract.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.framework.PageResponse;
import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.enums.*;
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
        detail.setDisclaimer("第一轮确定性示例规则包");
        detail.setRules(List.of(
                check("payment-days", false, Gate.PERFORMANCE, RiskType.PERFORMANCE),
                check("liability-cap", true, Gate.LIABILITY, RiskType.COMMERCIAL)));
        detail.setChecks(detail.getRules().stream().map(rule -> {
            CheckReferenceDto reference = new CheckReferenceDto();
            reference.setCheckCode(rule.getCheckCode());
            return reference;
        }).toList());
        detail.setStatus(PlaybookStatus.PUBLISHED);
        detail.setCreatedBy("system");
        detail.setCreatedAt(Instant.now());
        detail.setUpdatedAt(detail.getCreatedAt());
        detail.setPublishedAt(detail.getCreatedAt());
        detail.setContentSha256(hash(detail));
        store.savePlaybook(detail);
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
        Set<String> definitions = detail.getRules().stream()
                .map(CheckDefinitionDto::getCheckCode).collect(java.util.stream.Collectors.toSet());
        boolean invalid = definitions.size() != detail.getRules().size()
                || detail.getChecks().stream().anyMatch(c -> !definitions.contains(c.getCheckCode()))
                || detail.getRules().isEmpty();
        if (invalid) {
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

    private CheckDefinitionDto check(String code, boolean redLine, Gate gate, RiskType riskType) {
        CheckDefinitionDto check = new CheckDefinitionDto();
        check.setCheckCode(code);
        check.setGate(gate);
        check.setMatcher(Matcher.DETERMINISTIC);
        check.setCoverageMode(CoverageMode.FULL_SCAN);
        check.setRiskType(riskType);
        check.setRequired(true);
        check.setSeverity(redLine ? Severity.HIGH : Severity.MEDIUM);
        check.setRedLine(redLine);
        check.setAction(FindingAction.REPLACE);
        check.setPreferredText(redLine ? "赔偿责任上限应合理限定。" : "付款期限调整为三十日。");
        return check;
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
