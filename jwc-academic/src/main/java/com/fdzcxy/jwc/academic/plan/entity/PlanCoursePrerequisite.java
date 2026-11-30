package com.fdzcxy.jwc.academic.plan.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * plan_course_prerequisite 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("plan_course_prerequisite")
public class PlanCoursePrerequisite extends BaseEntity {

    /** program_course_id */
    private Long programCourseId;
    /** pre_program_course_id */
    private Long preProgramCourseId;
    /** min_score */
    private BigDecimal minScore;
    /** allow_concurrent */
    private Integer allowConcurrent;
    /** remark */
    private String remark;
}
