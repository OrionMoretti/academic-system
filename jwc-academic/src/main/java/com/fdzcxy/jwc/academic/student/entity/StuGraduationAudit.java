package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** stu_graduation_audit entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_graduation_audit")
public class StuGraduationAudit extends BaseEntity {

    /** 审核批次号 */
    private String auditBatchNo;

    /** 学生 */
    private Long studentId;

    /** 培养方案 */
    private Long programId;

    /** 应修总学分 */
    private BigDecimal totalRequired;

    /** 已修得总学分 */
    private BigDecimal totalEarned;

    /** 认定总学分 */
    private BigDecimal totalRecognized;

    /** 审核时 GPA */
    private BigDecimal gpa;

    /** 处分是否已解除；1 是 / 0 否 */
    private Integer disciplineCleared;

    /** PASS 毕业 / FAIL 未通过 / COMPLETED 结业 */
    private String result;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核人 */
    private Long auditorId;

    /** 审核时规则参数快照，便于复核 */
    private String ruleSnapshot;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
