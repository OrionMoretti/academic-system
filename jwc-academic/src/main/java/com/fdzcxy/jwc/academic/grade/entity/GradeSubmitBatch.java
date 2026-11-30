package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * grade_submit_batch 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("grade_submit_batch")
public class GradeSubmitBatch extends BaseEntity {

    /** 批次号 */
    private String batchNo;

    /** 教学班 */
    private Long classId;

    /** 提交教师 */
    private Long teacherId;

    /** 学期 */
    private Long termId;

    /** 提交人数 */
    private Integer studentCount;

    /** SUBMITTED / DEPT_APPROVED / ACADEMIC_APPROVED / REJECTED */
    private String status;

    /** 提交时间 */
    private LocalDateTime submitTime;

    /** 系部审核人 */
    private Long deptAuditBy;

    /** 系部审核时间 */
    private LocalDateTime deptAuditTime;

    /** 系部意见 */
    private String deptComment;

    /** 教务审核人 */
    private Long academicAuditBy;

    /** 教务审核时间 */
    private LocalDateTime academicAuditTime;

    /** 教务意见 */
    private String academicComment;

    /** 乐观锁版本号 */
    private Integer version;
}
