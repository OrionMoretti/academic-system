package com.fdzcxy.jwc.academic.warning.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 学业预警记录。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("warn_record")
public class WarnRecord extends BaseEntity {

    /** 预警批次 */
    private Long batchId;

    /** 学生 */
    private Long studentId;

    /** SCORE_WARNING 成绩警告 / ACADEMIC_CRISIS 学业危机警告 */
    private String warnType;

    /** SEMESTER / YEAR / TWO_YEAR */
    private String level;

    /** 学期 */
    private Long termId;

    /** 学年 */
    private String academicYear;

    /** 学期/学年 GPA */
    private BigDecimal gpa;

    /** 不及格学分 */
    private BigDecimal failedCredits;

    /** 修读总学分 */
    private BigDecimal totalCredits;

    /** 不及格比例 */
    private BigDecimal ratio;

    /** 命中时的阈值与规则快照 */
    private String thresholdSnapshot;

    /** ACTIVE 待处理 / HANDLED 已跟进 / CLOSED 已关闭 */
    private String status;

    /** 处理说明 */
    private String handleRemark;

    /** 备注 */
    private String remark;
}