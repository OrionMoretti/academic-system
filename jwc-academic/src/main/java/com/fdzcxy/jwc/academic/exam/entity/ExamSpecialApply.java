package com.fdzcxy.jwc.academic.exam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * exam_special_apply 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("exam_special_apply")
public class ExamSpecialApply extends BaseEntity {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** 原教学班 */
    private Long classId;

    /** 原课程学期 */
    private Long termId;

    /** MAKEUP 补考报名 / DELAY 缓考申请 */
    private String applyType;

    /** 原因；缓考必填 */
    private String reason;

    /** 证明材料 */
    private Long attachmentFileId;

    /** PENDING / APPROVED / REJECTED / WITHDRAWN */
    private String status;

    /** 审批流实例 */
    private Long wfInstanceId;

    /** 安排后的考试 */
    private Long examId;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核人 */
    private Long auditBy;

    /** 审核意见 */
    private String auditComment;

    /** 办结时间 */
    private LocalDateTime finishTime;

    /** 备注 */
    private String remark;
}
