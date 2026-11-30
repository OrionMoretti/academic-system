package com.fdzcxy.jwc.academic.plan.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * plan_program 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("plan_program")
public class PlanProgram extends BaseEntity {

    /** program_code */
    private String programCode;
    /** program_name */
    private String programName;
    /** major_id */
    private Long majorId;
    /** direction_id */
    private Long directionId;
    /** grade_year */
    private Integer gradeYear;
    /** study_form */
    private String studyForm;
    /** version_no */
    private Integer versionNo;
    /** total_credits */
    private BigDecimal totalCredits;
    /** duration_years */
    private BigDecimal durationYears;
    /** status */
    private String status;
    /** effective_term_id */
    private Long effectiveTermId;
    /** published_by */
    private Long publishedBy;
    /** published_time */
    private LocalDateTime publishedTime;
    /** dept_id */
    private Long deptId;
    /** remark */
    private String remark;
}
