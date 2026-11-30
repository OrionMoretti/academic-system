package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_course 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_course")
public class BaseCourse extends BaseEntity {

    /** course_code */
    private String courseCode;
    /** course_name */
    private String courseName;
    /** category_id */
    private Long categoryId;
    /** dept_id */
    private Long deptId;
    /** course_type */
    private String courseType;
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
    /** practice_weeks */
    private BigDecimal practiceWeeks;
    /** assess_type */
    private String assessType;
    /** score_mode */
    private String scoreMode;
    /** makeup_allowed */
    private Integer makeupAllowed;
    /** is_public_basic */
    private Integer isPublicBasic;
    /** status */
    private Integer status;
    /** intro */
    private String intro;
    /** remark */
    private String remark;
}
