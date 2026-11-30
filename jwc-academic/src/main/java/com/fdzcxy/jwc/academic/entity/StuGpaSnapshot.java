package com.fdzcxy.jwc.academic.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GPA 快照。stat_type=TERM 按学期；CUMULATIVE 为累计。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_gpa_snapshot")
public class StuGpaSnapshot extends BaseEntity {

    private Long studentId;
    private String statType;
    private Long termId;
    private String academicYear;
    private BigDecimal gpa;
    private BigDecimal totalCredits;
    private BigDecimal totalGradePoints;
    private LocalDateTime calcTime;
    private Integer version;
    private String remark;
}