package com.moonligh.contract.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.consult.framework.PageResponse;
import com.moonligh.consult.framework.Digests;
import com.moonligh.contract.api.enums.*;
import com.moonligh.contract.api.legal.*;
import com.moonligh.contract.store.ContractRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** 法条快照创建、复核、发布与退役。 */
@Service
public class LegalBasisService {
    private final ContractRepository store;
    private final ObjectMapper mapper;

    public LegalBasisService(ContractRepository store, ObjectMapper mapper) {
        this.store = store;
        this.mapper = mapper;
    }

    /** create。 */

    public LegalBasisSnapshotDetail create(CreateLegalBasisSnapshotRequest request, String accountId) {
        if (request.getDocumentName() == null || request.getDocumentName().isBlank()
                || request.getOriginalText() == null || request.getOriginalText().isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_MISSING);
        }
        LegalBasisSnapshotDetail detail = new LegalBasisSnapshotDetail();
        detail.setSnapshotId(store.nextId());
        detail.setDocumentName(request.getDocumentName());
        detail.setIssuingAuthority(request.getIssuingAuthority());
        detail.setArticleNumber(request.getArticleNumber());
        detail.setParagraphNumber(request.getParagraphNumber());
        detail.setItemNumber(request.getItemNumber());
        detail.setOriginalText(request.getOriginalText());
        detail.setPromulgationDate(request.getPromulgationDate());
        detail.setEffectiveDate(request.getEffectiveDate());
        detail.setExpiryDate(request.getExpiryDate());
        detail.setSourceUrl(request.getSourceUrl());
        detail.setVersionNo(request.getVersionNo());
        detail.setSupersedesSnapshotId(request.getSupersedesSnapshotId());
        detail.setSourceVerification(SourceVerification.UNVERIFIED);
        detail.setValidityStatus(ValidityStatus.CURRENT);
        detail.setTemporalApplicability(TemporalApplicability.APPLICABLE);
        detail.setStatus(LegalBasisSnapshotStatus.DRAFT);
        detail.setCreatedBy(accountId);
        detail.setCreatedAt(Instant.now());
        detail.setUpdatedAt(detail.getCreatedAt());
        detail.setContentSha256(hash(detail));
        store.saveLegalBasis(detail);
        return detail;
    }

    /** review。 */

    public LegalBasisSnapshotDetail review(ReviewLegalBasisRequest request, String reviewerId) {
        LegalBasisSnapshotDetail detail = get(request.getSnapshotId());
        if (detail.getStatus() != LegalBasisSnapshotStatus.DRAFT
                || !detail.getContentSha256().equals(request.getExpectedContentSha256())) {
            throw new BusinessException(ErrorCode.CONTRACT_LEGAL_BASIS_REVIEW_CONFLICT);
        }
        LegalBasisSnapshotDetail.ReviewRecord record = new LegalBasisSnapshotDetail.ReviewRecord();
        record.setReviewerId(reviewerId);
        record.setDecision(request.getDecision());
        record.setComment(request.getComment());
        record.setReviewedAt(Instant.now());
        detail.getReviews().add(record);
        store.saveLegalBasisReview(detail.getSnapshotId(), record);
        if (request.getDecision() == LegalBasisReviewDecision.APPROVE) {
            detail.setStatus(LegalBasisSnapshotStatus.REVIEWED);
            detail.setSourceVerification(SourceVerification.VERIFIED);
            detail.setVerifiedAt(record.getReviewedAt());
        }
        detail.setUpdatedAt(record.getReviewedAt());
        store.saveLegalBasis(detail);
        return detail;
    }

    /** publish。 */

    public LegalBasisSnapshotDetail publish(PublishLegalBasisRequest request) {
        LegalBasisSnapshotDetail detail = get(request.getSnapshotId());
        if (detail.getStatus() != LegalBasisSnapshotStatus.REVIEWED
                || !detail.getContentSha256().equals(request.getExpectedContentSha256())) {
            throw new BusinessException(ErrorCode.CONTRACT_LEGAL_BASIS_NOT_PUBLISHABLE);
        }
        detail.setStatus(LegalBasisSnapshotStatus.PUBLISHED);
        detail.setPublishedAt(Instant.now());
        detail.setUpdatedAt(detail.getPublishedAt());
        store.saveLegalBasis(detail);
        return detail;
    }

    /** retire。 */

    public LegalBasisSnapshotDetail retire(RetireLegalBasisRequest request) {
        LegalBasisSnapshotDetail detail = get(request.getSnapshotId());
        if (detail.getStatus() != LegalBasisSnapshotStatus.PUBLISHED
                || request.getReason() == null || request.getReason().isBlank()) {
            throw new BusinessException(ErrorCode.CONTRACT_LEGAL_BASIS_RETIRE_CONFLICT);
        }
        detail.setStatus(LegalBasisSnapshotStatus.RETIRED);
        detail.setRetirementReason(request.getReason());
        detail.setRetiredAt(Instant.now());
        detail.setUpdatedAt(detail.getRetiredAt());
        store.saveLegalBasis(detail);
        return detail;
    }

    /** get。 */

    public LegalBasisSnapshotDetail get(long snapshotId) {
        LegalBasisSnapshotDetail detail = store.findLegalBasis(snapshotId);
        if (detail == null) {
            throw new BusinessException(ErrorCode.CONTRACT_LEGAL_BASIS_SNAPSHOT_NOT_FOUND);
        }
        return detail;
    }

    /** list。 */

    public PageResponse<LegalBasisSnapshotDetail> list(String documentName,
                                                        LegalBasisSnapshotStatus status,
                                                        TemporalApplicability applicability,
                                                        int page, int size) {
        List<LegalBasisSnapshotDetail> values = store.findLegalBases().stream()
                .filter(s -> documentName == null || s.getDocumentName().contains(documentName))
                .filter(s -> status == null || status == s.getStatus())
                .filter(s -> applicability == null || applicability == s.getTemporalApplicability())
                .sorted(Comparator.comparing(LegalBasisSnapshotDetail::getSnapshotId)).toList();
        int from = Math.min(Math.max(0, page - 1) * size, values.size());
        int to = Math.min(from + size, values.size());
        return PageResponse.of(values.size(), page, size, values.subList(from, to));
    }

    private String hash(LegalBasisSnapshotDetail detail) {
        try {
            return Digests.sha256Hex(mapper.writeValueAsBytes(List.of(
                    detail.getDocumentName(),
                    detail.getArticleNumber() == null ? "" : detail.getArticleNumber(),
                    detail.getOriginalText(),
                    detail.getVersionNo() == null ? "" : detail.getVersionNo())));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
