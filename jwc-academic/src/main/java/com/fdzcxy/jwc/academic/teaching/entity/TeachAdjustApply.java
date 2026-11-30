package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_adjust_apply 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_adjust_apply")
public class TeachAdjustApply extends BaseEntity {

    /** 申请单号 */
    private String applyNo;

    /** 教学班 */
    private Long classId;

    /** 原排课记录；新排课时为空 */
    private Long scheduleId;

    /** CHANGE_TIME 调时间 / CHANGE_ROOM 调教室 / CHANGE_TEACHER 换教师 / SUSPEND 停课 */
    private String adjustType;

    /** 原因 */
    private String reason;

    /** 调整前排课快照，审计用 */
    private String oldSnapshot;

    /** 新教室 */
    private Long newClassroomId;

    /** 新时间片 */
    private Long newTimeSlotId;

    /** 新起始周 */
    private Integer newWeekStart;

    /** 新结束周 */
    private Integer newWeekEnd;

    /** 新周次模式 */
    private String newWeekPattern;

    /** 新教师 */
    private Long newTeacherId;

    /** PENDING / APPROVED / REJECTED / WITHDRAWN */
    private String status;

    /** 审批流实例 */
    private Long wfInstanceId;

    /** 申请人 */
    private Long applicantId;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 办结时间 */
    private LocalDateTime finishTime;

    /** 备注 */
    private String remark;
}
