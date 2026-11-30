package com.fdzcxy.jwc.academic.plan.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * plan_credit_substitution 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("plan_credit_substitution")
public class PlanCreditSubstitution extends BaseEntity {

    /** program_id */
    private Long programId;
    /** source_category_id */
    private Long sourceCategoryId;
    /** target_category_id */
    private Long targetCategoryId;
    /** max_credits */
    private BigDecimal maxCredits;
    /** effective_term_id */
    private Long effectiveTermId;
    /** status */
    private Integer status;
    /** remark */
    private String remark;
}
