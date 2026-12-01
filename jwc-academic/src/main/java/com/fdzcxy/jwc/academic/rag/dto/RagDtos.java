package com.fdzcxy.jwc.academic.rag.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 模块 15 RAG 入参。
 *
 * <p>所有校验放在 DTO，Controller 不写业务判断；业务性错误统一由 Service 抛 BizException。</p>
 */
public final class RagDtos {

    private RagDtos() {
    }

    /** 提问。 */
    @Data
    public static class ChatDTO {

        /** 为空表示新建会话。 */
        private Long conversationId;

        @NotBlank(message = "问题不能为空")
        @Size(min = 2, max = 500, message = "问题长度应在 2~500 字之间")
        private String question;
    }

    /** 回答反馈。 */
    @Data
    public static class FeedbackDTO {

        @NotBlank(message = "请选择评价")
        @Pattern(regexp = "USEFUL|NOT_USEFUL", message = "评价只能是 USEFUL 或 NOT_USEFUL")
        private String rating;

        @Size(max = 500, message = "意见不能超过 500 字")
        private String comment;
    }

    /** 知识文档新增/编辑。 */
    @Data
    public static class DocumentSaveDTO {

        @NotBlank(message = "标题不能为空")
        @Size(max = 200, message = "标题不能超过 200 字")
        private String title;

        @NotBlank(message = "文档类型不能为空")
        @Pattern(regexp = "REGULATION|GUIDE|NOTICE|PROGRAM|FAQ|OTHER", message = "文档类型不合法")
        private String docType;

        @NotBlank(message = "可见范围不能为空")
        @Pattern(regexp = "PUBLIC|STUDENT|TEACHER|ADMIN", message = "可见范围不合法")
        private String visibility;

        /** 限定院系，空表示全院可见。 */
        private Long deptId;

        @Size(max = 500, message = "摘要不能超过 500 字")
        private String summary;

        @NotBlank(message = "正文不能为空")
        @Size(max = 60000, message = "正文不能超过 6 万字")
        private String content;

        /** DRAFT/PUBLISHED，默认 PUBLISHED，便于管理员录入后立即参与检索。 */
        @Pattern(regexp = "DRAFT|PUBLISHED", message = "状态只能是 DRAFT 或 PUBLISHED")
        private String status;
    }
}