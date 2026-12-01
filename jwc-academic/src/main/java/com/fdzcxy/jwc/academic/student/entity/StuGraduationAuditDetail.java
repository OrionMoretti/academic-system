package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** stu_graduation_audit_detail entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_graduation_audit_detail")
public class StuGraduationAuditDetail extends BaseEntity {

    /** 毕业审核 */
    private Long auditId;

    /** 课程类别 */
    private Long categoryId;

    /** 应修学分 */
    private BigDecimal requiredCredits;

    /** 已修学分 */
    private BigDecimal earnedCredits;

    /** 缺口学分 */
    private BigDecimal gapCredits;

    /** 是否达标 */
    private Integer passFlag;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
