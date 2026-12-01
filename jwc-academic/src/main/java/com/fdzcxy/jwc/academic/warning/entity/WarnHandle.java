package com.fdzcxy.jwc.academic.warning.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 预警跟进记录。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("warn_handle")
public class WarnHandle extends BaseEntity {

    /** 预警记录 */
    private Long warnId;

    /** 跟进人 */
    private Long handlerId;

    /** TALK 谈话 / VISIT 家访 / PLAN 帮扶计划 / OTHER */
    private String handleType;

    /** 跟进内容 */
    private String content;

    /** 跟进时间 */
    private LocalDateTime handleTime;

    /** 下次跟进日期 */
    private LocalDate nextFollowDate;

    /** 备注 */
    private String remark;
}