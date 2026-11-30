package com.fdzcxy.jwc.academic.plan.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * plan_program_course 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("plan_program_course")
public class PlanProgramCourse extends BaseEntity {

    /** program_id */
    private Long programId;
    /** course_id */
    private Long courseId;
    /** term_no */
    private Integer termNo;
    /** category_id */
    private Long categoryId;
    /** credit */
    private BigDecimal credit;
    /** total_hours */
    private Integer totalHours;
    /** theory_hours */
    private Integer theoryHours;
    /** experiment_hours */
    private Integer experimentHours;
    /** practice_hours */
    private Integer practiceHours;
    /** assess_type */
    private String assessType;
    /** course_attr */
    private String courseAttr;
    /** sort_no */
    private Integer sortNo;
    /** remark */
    private String remark;
}
