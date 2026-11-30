package com.fdzcxy.jwc.academic.exam.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 考试与统考模块的请求 DTO 集合。
 *
 * <p>所有时间字段用字符串接收，Service 统一解析：
 * 日期 yyyy-MM-dd，时刻 HH:mm 或 HH:mm:ss，避免前端时区差异。</p>
 */
public final class ExamDtos {

    private ExamDtos() {
    }

    /** 新增/修改考试。 */
    @Data
    public static class ExamSaveDTO {
        private Long id;
        @NotNull(message = "学期不能为空")
        private Long termId;
        private Long classId;
        private Long courseId;
        /** FINAL / MAKEUP / DELAYED / UNIFIED */
        @NotBlank(message = "考试类型不能为空")
        private String examType;
        @NotBlank(message = "考试名称不能为空")
        @Size(max = 100, message = "考试名称不能超过100字")
        private String examName;
        @NotBlank(message = "考试日期不能为空")
        private String examDate;
        @NotBlank(message = "开始时间不能为空")
        private String startTime;
        @NotBlank(message = "结束时间不能为空")
        private String endTime;
        private Integer durationMinutes;
        private String remark;
        private List<ExamRoomDTO> rooms;
        private List<ExamInvigilatorDTO> invigilators;
    }

    /** 考试考场。 */
    @Data
    public static class ExamRoomDTO {
        @NotNull(message = "教室不能为空")
        private Long classroomId;
        private Integer seatCount;
        private Integer roomOrder;
        private String remark;
    }

    /** 监考安排。 */
    @Data
    public static class ExamInvigilatorDTO {
        @NotNull(message = "考场不能为空")
        private Long roomId;
        @NotNull(message = "监考教师不能为空")
        private Long teacherId;
        /** CHIEF / INVIGILATOR */
        private String role;
        private String remark;
    }

    /** 考场替换请求。 */
    @Data
    public static class RoomListDTO {
        @NotEmpty(message = "至少设置一个考场")
        private List<ExamRoomDTO> rooms;
    }

    /** 监考替换请求。 */
    @Data
    public static class InvigilatorListDTO {
        @NotEmpty(message = "至少设置一名监考")
        private List<ExamInvigilatorDTO> invigilators;
    }

    /** 冲突检测请求。 */
    @Data
    public static class ConflictQueryDTO {
        private Long examId;
        private Long termId;
        private Long classId;
        @NotBlank(message = "考试日期不能为空")
        private String examDate;
        @NotBlank(message = "开始时间不能为空")
        private String startTime;
        @NotBlank(message = "结束时间不能为空")
        private String endTime;
        private List<Long> classroomIds;
        private List<Long> invigilatorIds;
    }

    /** 自动排座请求。 */
    @Data
    public static class SeatingDTO {
        /** STUDENT_NO 按学号 / RANDOM 随机 */
        private String strategy = "STUDENT_NO";
        private Boolean overwrite = Boolean.TRUE;
    }

    /** 补考/缓考申请。 */
    @Data
    public static class SpecialApplyDTO {
        @NotNull(message = "教学班不能为空")
        private Long classId;
        @NotNull(message = "学期不能为空")
        private Long termId;
        /** MAKEUP / DELAY */
        @NotBlank(message = "申请类型不能为空")
        private String applyType;
        /** 缓考时指定考试安排 id */
        private Long examId;
        @Size(max = 500, message = "原因不能超过500字")
        private String reason;
        private Long attachmentFileId;
    }

    /** 补缓考审核。 */
    @Data
    public static class SpecialAuditDTO {
        @NotBlank(message = "审核结论不能为空")
        private String decision;
        @Size(max = 500, message = "审核意见不能超过500字")
        private String comment;
        private Long examId;
    }

    /** 补缓考批量审核。 */
    @Data
    public static class SpecialBatchAuditDTO {
        @NotEmpty(message = "请选择申请单")
        private List<Long> ids;
        @NotBlank(message = "审核结论不能为空")
        private String decision;
        @Size(max = 500, message = "审核意见不能超过500字")
        private String comment;
    }

    /** 统考成绩新增/修改。 */
    @Data
    public static class UnifiedScoreSaveDTO {
        private Long id;
        @NotNull(message = "学生不能为空")
        private Long studentId;
        @NotBlank(message = "考试类型不能为空")
        private String examType;
        @NotBlank(message = "考试名称不能为空")
        @Size(max = 100, message = "考试名称不能超过100字")
        private String examName;
        private String examDate;
        @DecimalMin(value = "0", message = "分数不能小于0")
        @DecimalMax(value = "999", message = "分数不能大于999")
        private BigDecimal score;
        @Size(max = 20, message = "等级结果不能超过20字")
        private String levelResult;
        @Size(max = 50, message = "证书编号不能超过50字")
        private String certificateNo;
        @Size(max = 500, message = "备注不能超过500字")
        private String remark;
    }
}