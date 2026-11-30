package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_class 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_class")
public class BaseClass extends BaseEntity {

    /** class_code */
    private String classCode;
    /** class_name */
    private String className;
    /** major_id */
    private Long majorId;
    /** direction_id */
    private Long directionId;
    /** grade_year */
    private Integer gradeYear;
    /** dept_id */
    private Long deptId;
    /** counselor_teacher_id */
    private Long counselorTeacherId;
    /** expected_graduate_year */
    private Integer expectedGraduateYear;
    /** status */
    private Integer status;
    /** remark */
    private String remark;
}
