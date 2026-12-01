package com.fdzcxy.jwc.academic.student.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 模块 10 学籍管理 DTO 集合。
 */
public final class StudentDtos {

    private StudentDtos() {
    }

    @Data
    public static class StudentUpdateDTO {
        @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
        private String phone;

        @Email
        @Size(max = 100)
        private String email;

        @Size(max = 255)
        private String address;

        @Size(max = 50)
        private String guardianName;

        @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "监护人手机号格式不正确")
        private String guardianPhone;

        @Size(max = 100)
        private String bankName;

        @Size(max = 64)
        private String bankAccount;
    }

    @Data
    public static class RegisterDTO {
        @NotNull
        private Long studentId;

        @NotNull
        private Long termId;

        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class BatchRegisterDTO {
        @NotNull
        private Long termId;

        @NotEmpty
        private List<Long> studentIds;
    }

    @Data
    public static class StatusChangeDTO {
        @NotNull
        private Long studentId;

        @NotBlank
        private String changeType;

        @Size(max = 500)
        @NotBlank
        private String reason;

        @NotNull
        private LocalDate effectiveDate;

        private LocalDate expectedEndDate;

        private Long targetMajorId;

        private Long targetDirectionId;

        private Long targetClassId;
    }

    @Data
    public static class AuditDTO {
        @Size(max = 500)
        private String opinion;
    }

    @Data
    public static class RecognitionDTO {
        @NotNull
        private Long studentId;

        @NotNull
        private Long courseId;

        @NotNull
        private Long categoryId;

        @NotNull
        private BigDecimal credits;

        @NotBlank
        private String sourceType;

        @Size(max = 200)
        private String title;

        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class RecognitionAuditDTO {
        @NotNull
        private Boolean pass;

        @Size(max = 500)
        private String opinion;
    }

    @Data
    public static class DisciplineDTO {
        @NotNull
        private Long studentId;

        @NotBlank
        private String disciplineType;

        @NotBlank
        @Size(max = 500)
        private String reason;

        @Size(max = 64)
        private String decisionNo;

        @NotNull
        private LocalDate decisionDate;
    }

    @Data
    public static class GraduationRunDTO {
        @NotNull
        private Integer gradeYear;

        private Long majorId;

        private String batchNo;
    }

    @Data
    public static class CertificateDTO {
        @NotNull
        private Long studentId;

        @NotBlank
        private String certificateType;

        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class CertificateReplaceDTO {
        @NotNull
        private Long oldCertificateId;

        @Size(max = 500)
        private String reason;
    }

    @Data
    public static class StudyDurationDTO {
        private List<Long> studentIds;
    }
}