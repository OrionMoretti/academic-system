package com.fdzcxy.jwc.academic.competition.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 模块 7 竞赛与竞赛学分的入参 DTO。
 */
public final class CompetitionDtos {

    private CompetitionDtos() {
    }

    @Data
    public static class CompetitionSaveDTO {
        @NotBlank(message = "竞赛代码不能为空")
        @Size(max = 32, message = "竞赛代码不能超过32个字符")
        private String competitionCode;

        @NotBlank(message = "竞赛名称不能为空")
        @Size(max = 200, message = "竞赛名称不能超过200个字符")
        private String competitionName;

        @NotBlank(message = "竞赛类型不能为空")
        private String competitionType;

        @NotBlank(message = "竞赛级别不能为空")
        private String level;

        @Size(max = 200, message = "主办方不能超过200个字符")
        private String organizer;

        @NotNull(message = "报名开始时间不能为空")
        private LocalDateTime signStartTime;

        @NotNull(message = "报名结束时间不能为空")
        private LocalDateTime signEndTime;

        private LocalDate competitionDate;

        private String description;

        private Long attachmentFileId;

        @Size(max = 500, message = "备注不能超过500个字符")
        private String remark;
    }

    @Data
    public static class RegistrationSaveDTO {
        @Size(max = 100, message = "团队名称不能超过100个字符")
        private String teamName;

        @Pattern(regexp = "LEADER|MEMBER|INDIVIDUAL", message = "团队角色不合法")
        private String teamRole;

        private Long advisorTeacherId;

        @Size(max = 20, message = "联系电话不能超过20个字符")
        private String contactPhone;

        @Size(max = 500, message = "备注不能超过500个字符")
        private String remark;
    }

    @Data
    public static class DecisionDTO {
        @NotBlank(message = "审核结论不能为空")
        @Pattern(regexp = "APPROVE|REJECT", message = "审核结论只能为 APPROVE 或 REJECT")
        private String decision;

        @Size(max = 500, message = "审核意见不能超过500个字符")
        private String comment;
    }

    @Data
    public static class AwardSaveDTO {
        @NotNull(message = "竞赛不能为空")
        private Long competitionId;

        @NotNull(message = "学生不能为空")
        private Long studentId;

        private Long registrationId;

        @NotBlank(message = "奖项级别不能为空")
        @Pattern(regexp = "FIRST|SECOND|THIRD|EXCELLENT", message = "奖项级别不合法")
        private String awardLevel;

        @Size(max = 200, message = "奖项名称不能超过200个字符")
        private String awardName;

        private LocalDate awardDate;

        @Size(max = 64, message = "证书编号不能超过64个字符")
        private String certificateNo;

        private Long certificateFileId;

        @Size(max = 500, message = "备注不能超过500个字符")
        private String remark;
    }

    @Data
    public static class RuleSaveDTO {
        @NotBlank(message = "竞赛类型不能为空")
        private String competitionType;

        @NotBlank(message = "竞赛级别不能为空")
        private String competitionLevel;

        @NotBlank(message = "奖项级别不能为空")
        private String awardLevel;

        @NotNull(message = "课程类别不能为空")
        private Long categoryId;

        @NotNull(message = "折算学分不能为空")
        @DecimalMin(value = "0.5", message = "折算学分不能小于0.5")
        private BigDecimal credit;

        @NotNull(message = "生效年份不能为空")
        private Integer effectiveYear;

        /** 1 启用 / 0 停用，默认启用 */
        private Integer status;

        @Size(max = 500, message = "备注不能超过500个字符")
        private String remark;
    }
}