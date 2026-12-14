package com.moonligh.contract.api.playbook;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.PlaybookStatus;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class PlaybookValidationResult {
    private String playbookCode;
    private Integer version;
    private PlaybookStatus status;
    private String contentSha256;
    private List<ValidationIssue> errors = new ArrayList<>();
    private List<ValidationIssue> warnings = new ArrayList<>();
    private ValidationMetrics metrics;
    private Instant validatedAt;
    @Getter
    @Setter
    public static class ValidationIssue {
        private String internalReasonCode;
        private String message;
        private String checkCode;
        private String location;
    }

    @Getter
    @Setter
    public static class ValidationMetrics {
        private Double profileExact;
        private Double redlineCheckCoverage;
        private Double redlineRecall;
        private Double evidenceOk;
        private Double absenceValid;
        private Double legalBasisValid;
    }
}
