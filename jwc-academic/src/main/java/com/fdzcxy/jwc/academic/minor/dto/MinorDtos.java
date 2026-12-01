package com.fdzcxy.jwc.academic.minor.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 模块 8（微专业与辅修）DTO 集合。
 * 只用于 Controller 入参，不直接暴露实体。
 */
public final class MinorDtos {

    private MinorDtos() {
    }

    /** 项目新增/修改。 */
    @Data
    public static class ProgramSaveDTO {
        @NotBlank(message = "项目代码不能为空")
        @Size(max = 32, message = "项目代码不能超过32个字符")
        private String programCode;

        @NotBlank(message = "项目名称不能为空")
        @Size(max = 200, message = "项目名称不能超过200个字符")
        private String programName;

        @NotBlank(message = "项目类型不能为空")
        private String programType;

        @NotNull(message = "开设院系不能为空")
        private Long deptId;

        @NotNull(message = "要求学分不能为空")
        @DecimalMin(value = "0.5", message = "要求学分必须大于0")
        private BigDecimal requiredCredits;

        @NotNull(message = "GPA门槛不能为空")
        private BigDecimal gpaThreshold;

        @NotBlank(message = "申请开始时间不能为空")
        private String applyStartTime;

        @NotBlank(message = "申请结束时间不能为空")
        private String applyEndTime;

        private BigDecimal studyDurationYears;

        @Size(max = 500, message = "说明不能超过500个字符")
        private String description;

        @Size(max = 500, message = "备注不能超过500个字符")
        private String remark;
    }

    /** 项目课程项。 */
    @Data
    public static class CourseItemDTO {
        @NotNull(message = "课程不能为空")
        private Long courseId;
        private Integer termNo;
        @NotNull(message = "课程学分不能为空")
        private BigDecimal credit;
        private String assessType;
        private Integer sortNo;
        @Size(max = 500, message = "备注不能超过500个字符")
        private String remark;
    }

    /** 项目课程批量保存。 */
    @Data
    public static class CourseSaveDTO {
        @NotEmpty(message = "至少选择一门课程")
        @Valid
        private List<CourseItemDTO> courses;
    }

    /** 提交项目申请。 */
    @Data
    public static class ApplyCreateDTO {
        @NotNull(message = "项目不能为空")
        private Long programId;
        @Size(max = 500, message = "备注不能超过500个字符")
        private String remark;
    }

    /** 审核意见。 */
    @Data
    public static class AuditDTO {
        @Size(max = 500, message = "审核意见不能超过500个字符")
        private String comment;
    }

    /** 项目选课。 */
    @Data
    public static class SelectionCreateDTO {
        @NotNull(message = "项目申请不能为空")
        private Long applyId;
        @NotNull(message = "教学班不能为空")
        private Long classId;
    }

    /** 延长修读申请。 */
    @Data
    public static class ExtendCreateDTO {
        @NotBlank(message = "申请截止日期不能为空")
        private String requestedEndDate;
        @NotBlank(message = "申请理由不能为空")
        @Size(max = 500, message = "申请理由不能超过500个字符")
        private String reason;
    }
}