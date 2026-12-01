package com.fdzcxy.jwc.academic.warning.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 预警通知记录。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("warn_notice")
public class WarnNotice extends BaseEntity {

    /** 预警记录 */
    private Long warnId;

    /** STUDENT / PARENT / DEPT */
    private String targetType;

    /** 接收人用户 ID；家长通知为空 */
    private Long targetUserId;

    /** 掩码联系方式，如 138****1234 */
    private String contactMasked;

    /** PORTAL / SMS / EMAIL / PRINT */
    private String channel;

    /** PENDING / SENT / FAILED */
    private String sendStatus;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 操作人 */
    private Long operatorId;

    /** 备注 */
    private String remark;
}