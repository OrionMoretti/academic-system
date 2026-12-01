package com.fdzcxy.jwc.academic.minor.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 辅修/微专业项目。
 * 三类项目共用一张表：MINOR_DEGREE 辅修学位、MINOR_MAJOR 辅修专业、MICRO 微专业。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("minor_program")
public class MinorProgram extends BaseEntity {

    private String programCode;
    private String programName;
    private String programType;
    private Long deptId;
    private BigDecimal requiredCredits;
    private BigDecimal gpaThreshold;
    private LocalDateTime applyStartTime;
    private LocalDateTime applyEndTime;
    private BigDecimal studyDurationYears;
    private String status;
    private String description;
    private String remark;
}