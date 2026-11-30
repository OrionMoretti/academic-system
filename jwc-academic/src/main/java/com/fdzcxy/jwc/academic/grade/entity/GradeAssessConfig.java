package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * grade_assess_config 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("grade_assess_config")
public class GradeAssessConfig extends BaseEntity {

    /** 教学班 */
    private Long classId;

    /** USUAL 平时 / MIDTERM 半期 / EXPERIMENT 实验 / FINAL 期末 */
    private String componentType;

    /** 显示名称，如“平时成绩” */
    private String componentName;

    /** 占总评比例，同一教学班四项合计必须 = 100.00 */
    private BigDecimal weight;

    /** 分项满分 */
    private BigDecimal fullScore;

    /** 排序 */
    private Integer sortNo;

    /** 1 启用 / 0 停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
