package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_course_link 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_course_link")
public class BaseCourseLink extends BaseEntity {

    /** course_id */
    private Long courseId;
    /** linked_course_id */
    private Long linkedCourseId;
    /** link_type */
    private String linkType;
    /** must_together */
    private Integer mustTogether;
    /** remark */
    private String remark;
}
