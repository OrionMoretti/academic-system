package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_term 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_term")
public class BaseTerm extends BaseEntity {

    /** term_code */
    private String termCode;
    /** academic_year */
    private String academicYear;
    /** term_no */
    private Integer termNo;
    /** start_date */
    private LocalDate startDate;
    /** end_date */
    private LocalDate endDate;
    /** teaching_weeks */
    private Integer teachingWeeks;
    /** is_current */
    private Integer isCurrent;
    /** status */
    private Integer status;
    /** remark */
    private String remark;
}
