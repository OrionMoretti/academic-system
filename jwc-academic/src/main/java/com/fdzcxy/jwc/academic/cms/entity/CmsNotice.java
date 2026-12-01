package com.fdzcxy.jwc.academic.cms.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 通知实体，对应 cms_notice。
 * 正文为富文本，写入与输出前由 CmsSupport 做基础 XSS 过滤。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("cms_notice")
public class CmsNotice extends BaseEntity {

    private String title;
    private String noticeType;
    private String summary;
    private String content;
    private Long publisherId;
    private LocalDateTime publishTime;
    private LocalDateTime expireTime;
    private String targetType;
    private Long targetId;
    private Integer topFlag;
    private String status;
    private Long attachmentFileId;
    private String remark;
}