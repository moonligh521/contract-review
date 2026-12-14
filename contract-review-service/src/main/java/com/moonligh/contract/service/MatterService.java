package com.moonligh.contract.service;

import com.moonligh.consult.framework.BusinessException;
import com.moonligh.consult.framework.ErrorCode;
import com.moonligh.contract.api.matter.CreateMatterRequest;
import com.moonligh.contract.api.matter.MatterDetail;
import com.moonligh.contract.store.ContractRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;

/** 事项创建与查询。 */
@Service
public class MatterService {
    private final ContractRepository store;

    public MatterService(ContractRepository store) {
        this.store = store;
    }

    /** create。 */

    public MatterDetail create(CreateMatterRequest request, String accountId) {
        if (request.getTitle() == null || request.getTitle().isBlank()
                || request.getContractType() == null || request.getStance() == null
                || request.getPosture() == null) {
            throw new BusinessException(ErrorCode.PARAM_MISSING);
        }
        MatterDetail detail = new MatterDetail();
        detail.setMatterId(store.nextId());
        detail.setTitle(request.getTitle().trim());
        detail.setContractType(request.getContractType());
        detail.setStance(request.getStance());
        detail.setPosture(request.getPosture());
        detail.setLegalAsOfDate(request.getLegalAsOfDate() == null
                ? LocalDate.now() : request.getLegalAsOfDate());
        detail.setCreatedAt(Instant.now());
        detail.setCreatedBy(accountId);
        detail.setDocumentCount(0);
        detail.setReviewCount(0);
        store.saveMatter(detail);
        return detail;
    }

    /** get。 */

    public MatterDetail get(long matterId, String accountId) {
        MatterDetail matter = store.findMatter(matterId);
        if (matter == null || !accountId.equals(matter.getCreatedBy())) {
            throw new BusinessException(ErrorCode.CONTRACT_MATTER_NOT_FOUND);
        }
        matter.setDocumentCount(store.countDocuments(matterId));
        matter.setReviewCount(store.countReviews(matterId));
        return matter;
    }
}
