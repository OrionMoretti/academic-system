package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_course_prerequisite 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_course_prerequisite")
public class BaseCoursePrerequisite extends BaseEntity {

    /** course_id */
    private Long courseId;
    /** pre_course_id */
    private Long preCourseId;
    /** min_score */
    private BigDecimal minScore;
    /** allow_concurrent */
    private Integer allowConcurrent;
    /** remark */
    private String remark;
}
