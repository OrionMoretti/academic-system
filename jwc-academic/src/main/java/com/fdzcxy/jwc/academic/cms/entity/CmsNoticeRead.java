package com.fdzcxy.jwc.academic.cms.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 通知已读实体，对应 cms_notice_read。
 * (notice_id, user_id) 唯一，重复打开详情不会重复写入。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("cms_notice_read")
public class CmsNoticeRead extends BaseEntity {

    private Long noticeId;
    private Long userId;
    private LocalDateTime readTime;
}