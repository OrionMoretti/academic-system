package com.fdzcxy.jwc.academic.application.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 十类申请单的提交 DTO。
 *
 * <p>controller 接收 JSON 后按 type 转换为对应 DTO；必填项在各 handler 中校验，
 * 便于不同申请类型复用同一套通用端点。</p>
 */
public final class ApplicationDtos {

    private ApplicationDtos() {
    }

    @Data
    public static class DirectionSplitDTO {
        private Long targetDirectionId;
        private Long studyTermId;
        private String reason;
    }

    @Data
    public static class MajorTransferDTO {
        private Long toMajorId;
        private Long toClassId;
        private Long effectiveTermId;
        private String reason;
    }

    @Data
    public static class InnovationCreditDTO {
        private String sourceType;
        private Long sourceRefId;
        private String title;
        private BigDecimal credits;
        private Long categoryId;
        private Long attachmentFileId;
        private String remark;
    }

    @Data
    public static class CertificatePrintDTO {
        private String certificateType;
        private String language;
        private Integer copies;
        private String purpose;
        private String deliveryMode;
        private String recipientAddress;
    }

    @Data
    public static class BankAccountChangeDTO {
        private String newBankName;
        private String newAccountNo;
        private String reason;
        private Long attachmentFileId;
    }

    @Data
    public static class AttendanceExemptionDTO {
        private Long termId;
        private Long classId;
        private String applyType;
        private String reason;
        private String conflictDesc;
        private Long attachmentFileId;
    }

    @Data
    public static class VeteranExemptionDTO {
        private Long courseId;
        private LocalDate enlistmentDate;
        private LocalDate dischargeDate;
        private Long certificateFileId;
        private String reason;
    }

    @Data
    public static class EarlyGraduationDTO {
        private Long programId;
        private Long expectedGraduationTermId;
        private String reason;
    }

    @Data
    public static class CreditOverrideDTO {
        private Long termId;
        private BigDecimal currentCredits;
        private BigDecimal requestedCredits;
        private String overrideType;
        private String reason;
    }

    @Data
    public static class ExtendStudyDTO {
        private String extendType;
        private LocalDate requestedEndDate;
        private String reason;
    }
}