package com.fdzcxy.jwc.academic.cms.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 模块 12 公共信息出参。
 * 不直接透出实体，避免 deleted/version 等内部字段进入接口。
 */
public final class CmsVos {

    private CmsVos() {
    }

    @Data
    public static class NoticeVO {
        private Long id;
        private String title;
        private String noticeType;
        private String summary;
        private String content;
        private Long publisherId;
        private String publisherName;
        private LocalDateTime publishTime;
        private LocalDateTime expireTime;
        private String targetType;
        private Long targetId;
        private Integer topFlag;
        private String status;
        private Long attachmentFileId;
        private String remark;
        private Boolean readFlag;
        private Long readCount;
    }

    @Data
    public static class GuideVO {
        private Long id;
        private String title;
        private String category;
        private String content;
        private Integer sortNo;
        private Integer status;
        private Long publisherId;
        private String publisherName;
        private LocalDateTime publishTime;
        private String remark;
    }

    @Data
    public static class ContactVO {
        private Long id;
        private Long deptId;
        private String deptName;
        private String contactName;
        private String duty;
        private String phone;
        private String officeRoom;
        private String email;
        private Integer sortNo;
        private Integer status;
        private String remark;
    }

    @Data
    public static class MessageVO {
        private Long id;
        private Long rootId;
        private Long parentId;
        private Long senderId;
        private String senderName;
        private Long receiverId;
        private String receiverName;
        private String title;
        private String content;
        private String messageType;
        private Integer isRead;
        private String status;
        private LocalDateTime createTime;
    }

    @Data
    public static class MessageThreadVO {
        private MessageVO root;
        private List<MessageVO> replies = new ArrayList<>();
        private String status;
        private String counterpartName;
    }

    @Data
    public static class ResponderVO {
        private Long userId;
        private String username;
        private String realName;
        private String userType;
        private String roleNames;
        private String deptName;
    }
}