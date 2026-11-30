package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_grade 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_grade")
public class BaseGrade extends BaseEntity {

    /** grade_year */
    private Integer gradeYear;
    /** grade_name */
    private String gradeName;
    /** enrollment_year */
    private Integer enrollmentYear;
    /** status */
    private Integer status;
}
