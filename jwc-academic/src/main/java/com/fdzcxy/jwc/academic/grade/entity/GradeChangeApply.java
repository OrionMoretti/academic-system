package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * grade_change_apply 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("grade_change_apply")
public class GradeChangeApply extends BaseEntity {

    /** 申请单号 */
    private String applyNo;

    /** 成绩记录 */
    private Long gradeId;

    /** 教学班 */
    private Long classId;

    /** 学生 */
    private Long studentId;

    /** 修改前总评 */
    private BigDecimal oldTotalScore;

    /** 修改后总评 */
    private BigDecimal newTotalScore;

    /** 修改前绩点 */
    private BigDecimal oldGradePoint;

    /** 修改后绩点 */
    private BigDecimal newGradePoint;

    /** 修改原因 */
    private String reason;

    /** 佐证附件 */
    private Long attachmentFileId;

    /** 系部初审人 */
    private Long deptAuditBy;

    /** 系部初审时间 */
    private LocalDateTime deptAuditTime;

    /** 系部初审意见 */
    private String deptAuditComment;

    /** 教务复审人 */
    private Long academicAuditBy;

    /** 教务复审时间 */
    private LocalDateTime academicAuditTime;

    /** 教务复审意见 */
    private String academicAuditComment;

    /** PENDING / DEPT_APPROVED / APPROVED / REJECTED / WITHDRAWN */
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
