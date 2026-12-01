package com.fdzcxy.jwc.academic.cms.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 留言实体，对应 cms_message。
 * root_id=0 为根问题；回复继承 root_id，parent_id 指向被回复消息。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("cms_message")
public class CmsMessage extends BaseEntity {

    private Long rootId;
    private Long parentId;
    private Long senderId;
    private Long receiverId;
    private String title;
    private String content;
    private String messageType;
    private Long attachmentFileId;
    private Integer isRead;
    private LocalDateTime readTime;
    private String status;
    private String remark;
}