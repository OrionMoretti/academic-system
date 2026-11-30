package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_major 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_major")
public class BaseMajor extends BaseEntity {

    /** major_code */
    private String majorCode;
    /** major_name */
    private String majorName;
    /** dept_id */
    private Long deptId;
    /** discipline_type */
    private String disciplineType;
    /** degree_type */
    private String degreeType;
    /** study_form */
    private String studyForm;
    /** standard_duration */
    private BigDecimal standardDuration;
    /** graduation_credits */
    private BigDecimal graduationCredits;
    /** annual_tuition */
    private BigDecimal annualTuition;
    /** status */
    private Integer status;
    /** sort_no */
    private Integer sortNo;
    /** remark */
    private String remark;
}
