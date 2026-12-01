package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** stu_status_change entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_status_change")
public class StuStatusChange extends BaseEntity {

    /** 异动编号 */
    private String changeNo;

    /** 学生 */
    private Long studentId;

    /** SUSPEND 休学 / RESUME 复学 / RETAIN 保留学籍 / WITHDRAW 退学 / ENLIST 入伍 / RETIRE 退役 / TRANSFER_IN 转入 / TRANSFER_OUT 转出 */
    private String changeType;

    /** 原学籍状态 */
    private String fromStatus;

    /** 新学籍状态 */
    private String toStatus;

    /** 生效日期 */
    private LocalDate effectiveDate;

    /** 预计结束日期（休学/保留/入伍） */
    private LocalDate expectedEndDate;

    /** target major id */
    private Long targetMajorId;

    /** target direction id */
    private Long targetDirectionId;

    /** target class id */
    private Long targetClassId;

    /** 原因 */
    private String reason;

    /** 证明材料 */
    private Long attachmentFileId;

    /** PENDING / APPROVED / REJECTED / CANCELED */
    private String status;

    /** 审批流实例 */
    private Long wfInstanceId;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 办结时间 */
    private LocalDateTime finishTime;

    /** 经办人 */
    private Long operatorId;

    /** 备注 */
    private String remark;
}
