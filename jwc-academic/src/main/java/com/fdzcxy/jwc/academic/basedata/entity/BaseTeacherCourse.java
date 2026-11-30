package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_teacher_course 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_teacher_course")
public class BaseTeacherCourse extends BaseEntity {

    /** teacher_id */
    private Long teacherId;
    /** course_id */
    private Long courseId;
    /** can_teach */
    private Integer canTeach;
    /** priority */
    private Integer priority;
    /** remark */
    private String remark;
}
