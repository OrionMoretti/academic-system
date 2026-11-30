package com.fdzcxy.jwc.academic.teaching.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 模块 3 的入参 DTO。
 *
 * <p>Controller 只接收这里的 DTO，不直接接收实体；所有跨表一致性、状态机校验在 Service 完成。</p>
 */
public final class TeachingDtos {

    private TeachingDtos() {
    }

    @Data
    public static class PlanSaveDTO {
        @NotNull
        private Long termId;
        @NotNull
        private Long courseId;
        @NotNull
        private Long deptId;
        private Long programId;
        private Integer gradeYear;
        private Long majorId;
        private Long directionId;
        private Integer expectedClassCount;
        private Integer expectedStudents;
        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class PlanCopyDTO {
        @NotNull
        private Long fromTermId;
        @NotNull
        private Long toTermId;
        private Long deptId;
    }

    @Data
    public static class ReasonDTO {
        @Size(max = 500)
        private String reason;
    }

    @Data
    public static class GenerateClassesDTO {
        private Integer classCount;
    }

    @Data
    public static class ClassSaveDTO {
        private Long planId;
        @Size(max = 64)
        private String classCode;
        @Size(max = 100)
        private String className;
        @NotNull
        private Long courseId;
        @NotNull
        private Long termId;
        private Long deptId;
        private String classType;
        private BigDecimal credit;
        private Integer totalHours;
        private Integer capacity;
        private Long mainTeacherId;
        private String campus;
        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class ClassStatusDTO {
        @NotBlank
        private String status;
    }

    @Data
    public static class ClassBatchDTO {
        @NotEmpty
        @Valid
        private List<ClassSaveDTO> classes;
    }

    @Data
    public static class TeacherItemDTO {
        @NotNull
        private Long teacherId;
        private String teacherRole;
        private Integer teachHours;
    }

    @Data
    public static class TeacherAssignDTO {
        @NotEmpty
        @Valid
        private List<TeacherItemDTO> teachers;
    }

    @Data
    public static class ScopeItemDTO {
        @NotBlank
        private String scopeType;
        @NotNull
        private Long refId;
        private Integer isRequired;
    }

    @Data
    public static class ScopeAssignDTO {
        @NotEmpty
        @Valid
        private List<ScopeItemDTO> scopes;
    }

    @Data
    public static class TextbookItemDTO {
        @NotNull
        private Long textbookId;
        private Integer orderRequired;
        private BigDecimal discountPrice;
        private String remark;
    }

    @Data
    public static class TextbookAssignDTO {
        private List<TextbookItemDTO> textbooks;
    }

    @Data
    public static class ScheduleSaveDTO {
        @NotNull
        private Long classId;
        @NotNull
        private Long classroomId;
        @NotNull
        private Long timeSlotId;
        private Integer weekStart;
        private Integer weekEnd;
        private String weekPattern;
        private String scheduleType;
        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class ScheduleBatchDTO {
        @NotEmpty
        @Valid
        private List<ScheduleSaveDTO> schedules;
    }

    @Data
    public static class ConflictQueryDTO {
        private Long termId;
        private Long classId;
        private Long classroomId;
        private Long timeSlotId;
        private Integer weekStart;
        private Integer weekEnd;
        private String weekPattern;
        private String scheduleType;
        private Long excludeScheduleId;
    }

    @Data
    public static class AutoRequestDTO {
        @NotNull
        private Long termId;
        private List<Long> classIds;
        private Integer weeklySessions;
        private Boolean allowEvening;
        private Boolean avoidFriday;
        private Integer maxSeconds;
    }

    @Data
    public static class AutoAssignmentDTO {
        private Long classId;
        private Long classroomId;
        private Long timeSlotId;
        private Integer weekStart;
        private Integer weekEnd;
        private String weekPattern;
        private String scheduleType;
    }

    @Data
    public static class AutoCommitDTO {
        private String requestId;
        @NotEmpty
        @Valid
        private List<AutoAssignmentDTO> assignments;
    }

    @Data
    public static class PublishDTO {
        @NotNull
        private Long termId;
        private List<Long> classIds;
    }

    @Data
    public static class UnpublishDTO {
        @NotNull
        private Long termId;
    }

    @Data
    public static class AdjustApplyDTO {
        @NotNull
        private Long scheduleId;
        @NotBlank
        private String adjustType;
        @NotBlank
        @Size(max = 500)
        private String reason;
        private Long newClassroomId;
        private Long newTimeSlotId;
        private Integer newWeekStart;
        private Integer newWeekEnd;
        private String newWeekPattern;
        private Long newTeacherId;
    }

    @Data
    public static class ApproveDTO {
        @Size(max = 500)
        private String comment;
    }

    @Data
    public static class BorrowItemDTO {
        @NotNull
        private Long classroomId;
        @NotNull
        private LocalDate borrowDate;
        @NotNull
        private Integer startSection;
        @NotNull
        private Integer endSection;
        private String remark;
    }

    @Data
    public static class BorrowSaveDTO {
        @NotBlank
        @Size(max = 200)
        private String purpose;
        @NotNull
        private Integer expectedPeople;
        @Size(max = 20)
        private String contactPhone;
        @NotEmpty
        @Valid
        private List<BorrowItemDTO> items;
        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class BorrowConflictDTO {
        @NotEmpty
        @Valid
        private List<BorrowItemDTO> items;
    }
}