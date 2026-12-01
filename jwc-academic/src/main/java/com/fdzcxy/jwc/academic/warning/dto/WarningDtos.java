package com.fdzcxy.jwc.academic.warning.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 模块 11 学业预警 DTO 集合。
 */
public final class WarningDtos {

    private WarningDtos() {
    }

    @Data
    public static class RunBatchDTO {
        @NotNull(message = "学期不能为空")
        private Long termId;

        /** SEMESTER / YEAR / TWO_YEAR */
        @NotBlank(message = "批次类型不能为空")
        private String batchType;

        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class HandleDTO {
        /** TALK / VISIT / PLAN / OTHER */
        @NotBlank(message = "跟进方式不能为空")
        private String handleType;

        @NotBlank(message = "跟进内容不能为空")
        @Size(max = 2000)
        private String content;

        private LocalDate nextFollowDate;

        @Size(max = 500)
        private String remark;
    }

    @Data
    public static class StatusDTO {
        /** HANDLED / CLOSED */
        @NotBlank(message = "状态不能为空")
        private String status;

        @Size(max = 500)
        private String handleRemark;
    }

    @Data
    public static class NoticeDTO {
        /** STUDENT / PARENT / DEPT */
        @NotBlank(message = "通知对象不能为空")
        private String targetType;

        /** PORTAL / PRINT */
        @NotBlank(message = "通知渠道不能为空")
        private String channel;

        @Size(max = 500)
        private String remark;
    }
}