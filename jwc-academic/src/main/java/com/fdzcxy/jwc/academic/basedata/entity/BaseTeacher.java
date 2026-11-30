package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_teacher 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_teacher")
public class BaseTeacher extends BaseEntity {

    /** teacher_no */
    private String teacherNo;
    /** user_id */
    private Long userId;
    /** teacher_name */
    private String teacherName;
    /** gender */
    private Integer gender;
    /** dept_id */
    private Long deptId;
    /** title */
    private String title;
    /** degree */
    private String degree;
    /** phone */
    private String phone;
    /** email */
    private String email;
    /** teacher_type */
    private String teacherType;
    /** hire_date */
    private LocalDate hireDate;
    /** status */
    private Integer status;
    /** remark */
    private String remark;
}
