package com.fdzcxy.jwc.academic.cms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模块 12 公共信息入参。
 * 所有日期使用 yyyy-MM-dd HH:mm:ss，由全局 Jackson 配置解析。
 */
public final class CmsDtos {

    private CmsDtos() {
    }

    /** 通知新增/修改。 */
    @Data
    public static class NoticeSaveDTO {
        @NotBlank(message = "通知标题不能为空")
        @Size(max = 200, message = "通知标题不能超过 200 字")
        private String title;

        @Pattern(regexp = "NORMAL|IMPORTANT", message = "通知类型只能为 NORMAL 或 IMPORTANT")
        private String noticeType = "NORMAL";

        @Size(max = 500, message = "摘要不能超过 500 字")
        private String summary;

        @NotBlank(message = "通知正文不能为空")
        private String content;

        @Pattern(regexp = "ALL|DEPT|ROLE|USER", message = "目标类型不合法")
        private String targetType = "ALL";

        private Long targetId;
        private Integer topFlag = 0;
        private LocalDateTime expireTime;
        private Boolean publishNow = Boolean.FALSE;
        private String remark;
    }

    /** 办事指南新增/修改。 */
    @Data
    public static class GuideSaveDTO {
        @NotBlank(message = "指南标题不能为空")
        @Size(max = 200, message = "指南标题不能超过 200 字")
        private String title;

        @Size(max = 50, message = "分类不能超过 50 字")
        private String category;

        @NotBlank(message = "指南正文不能为空")
        private String content;

        private Integer sortNo = 0;
        private Integer status = 1;
        private String remark;
    }

    /** 教学管理人员联系方式新增/修改。 */
    @Data
    public static class ContactSaveDTO {
        private Long deptId;

        @NotBlank(message = "联系人姓名不能为空")
        @Size(max = 50, message = "姓名不能超过 50 字")
        private String contactName;

        @Size(max = 100, message = "职责不能超过 100 字")
        private String duty;

        @Pattern(regexp = "^$|^[0-9+\\-() ]{6,20}$", message = "办公电话格式不正确")
        private String phone;

        @Size(max = 100, message = "办公地点不能超过 100 字")
        private String officeRoom;

        @Pattern(regexp = "^$|^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$", message = "邮箱格式不正确")
        private String email;

        private Integer sortNo = 0;
        private Integer status = 1;
        private String remark;
    }

    /** 学生/教师发起留言。 */
    @Data
    public static class MessageCreateDTO {
        @NotBlank(message = "留言标题不能为空")
        @Size(max = 200, message = "标题不能超过 200 字")
        private String title;

        @NotBlank(message = "留言内容不能为空")
        @Size(max = 2000, message = "留言内容不能超过 2000 字")
        private String content;

        private Long receiverId;
    }

    /** 回复留言。 */
    @Data
    public static class MessageReplyDTO {
        @NotBlank(message = "回复内容不能为空")
        @Size(max = 2000, message = "回复内容不能超过 2000 字")
        private String content;
    }
}