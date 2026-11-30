package com.fdzcxy.jwc.academic.enrollment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 模块 4 选课管理请求 DTO。
 *
 * <p>时间统一用字符串接收（yyyy-MM-dd HH:mm:ss），由 Service 解析为 LocalDateTime，
 * 避免前后端因时区/格式不一致产生隐性错误。</p>
 */
public final class EnrollmentDtos {

    private EnrollmentDtos() {
    }

    @Data
    public static class RoundSaveDTO {
        @NotNull(message = "学期不能为空")
        private Long termId;
        @NotBlank(message = "轮次编码不能为空")
        private String roundCode;
        @NotBlank(message = "轮次名称不能为空")
        private String roundName;
        private String roundType;
        private String mode;
        private String scopeDesc;
        private String startTime;
        private String endTime;
        private String lotteryTime;
        private String withdrawStartTime;
        private String withdrawEndTime;
        private BigDecimal maxCredits;
        private BigDecimal minCredits;
        private Boolean allowWithdraw;
        private Integer sortNo;
    }

    @Data
    public static class RoundScopeDTO {
        @NotNull(message = "范围类型不能为空")
        private String scopeType;
        @NotNull(message = "范围对象不能为空")
        private Long refId;
        private String remark;
    }

    @Data
    public static class RoundClassDTO {
        @NotNull(message = "教学班不能为空")
        private Long classId;
        private Integer capacityLimit;
        private Integer reservedSeats;
        private Integer sortNo;
    }

    @Data
    public static class SelectionCheckDTO {
        @NotNull(message = "轮次不能为空")
        private Long roundId;
        @NotNull(message = "教学班不能为空")
        private Long classId;
        private String applyType;
        private Integer choiceNo;
    }

    @Data
    public static class SelectionCreateDTO extends SelectionCheckDTO {
        private String remark;
    }

    @Data
    public static class WithdrawApplyDTO {
        @NotBlank(message = "退选原因不能为空")
        private String reason;
    }

    @Data
    public static class WithdrawAuditDTO {
        @NotNull(message = "审批结论不能为空")
        private Boolean approved;
        private String rejectReason;
    }

    @Data
    public static class RetakeApplyDTO {
        @NotNull(message = "课程不能为空")
        private Long courseId;
        private String retakeType;
        private Long originalGradeId;
        private String reason;
    }

    @Data
    public static class RetakeAuditDTO {
        @NotNull(message = "审批结论不能为空")
        private Boolean approved;
        private String rejectReason;
        private BigDecimal feeAmount;
    }

    @Data
    public static class PaymentRecordDTO {
        @NotNull(message = "缴费金额不能为空")
        private BigDecimal amount;
        private String paymentMethod;
        private String transactionNo;
        private String paidTime;
    }

    @Data
    public static class TextbookOrderDTO {
        @NotNull(message = "学期不能为空")
        private Long termId;
        @NotNull(message = "教材明细不能为空")
        private List<TextbookItemDTO> items;
    }

    @Data
    public static class TextbookItemDTO {
        @NotNull(message = "教学班不能为空")
        private Long classId;
        @NotNull(message = "教材不能为空")
        private Long textbookId;
        private Integer quantity;
    }

    @Data
    public static class TextbookStatusDTO {
        @NotBlank(message = "状态不能为空")
        private String status;
    }
}