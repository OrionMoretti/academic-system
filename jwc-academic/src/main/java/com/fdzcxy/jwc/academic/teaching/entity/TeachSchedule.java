package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_schedule 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_schedule")
public class TeachSchedule extends BaseEntity {

    /** 教学班 */
    private Long classId;

    /** 学期（冗余，便于冲突查询） */
    private Long termId;

    /** 教室 */
    private Long classroomId;

    /** 时间片 */
    private Long timeSlotId;

    /** 起始周 */
    private Integer weekStart;

    /** 结束周 */
    private Integer weekEnd;

    /** ALL 全周 / ODD 单周 / EVEN 双周 / `1-8,10-16` 自定义 */
    private String weekPattern;

    /** THEORY / LAB / EXAM */
    private String scheduleType;

    /** 1 有效 / 0 已调停 */
    private Integer status;

    /** DRAFT 草稿 / PUBLISHED 已发布（学生可见） */
    private String publishStatus;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 产生/修改该安排的调课申请 */
    private Long adjustApplyId;

    /** 备注 */
    private String remark;
}
