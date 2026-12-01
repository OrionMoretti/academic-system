package com.fdzcxy.jwc.academic.minor.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 辅修/微专业培养计划课程。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("minor_program_course")
public class MinorProgramCourse extends BaseEntity {

    private Long programId;
    private Long courseId;
    private Integer termNo;
    private BigDecimal credit;
    private String assessType;
    private Integer sortNo;
    private String remark;
}