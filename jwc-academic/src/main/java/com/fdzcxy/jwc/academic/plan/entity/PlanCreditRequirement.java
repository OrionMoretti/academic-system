package com.fdzcxy.jwc.academic.plan.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * plan_credit_requirement 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("plan_credit_requirement")
public class PlanCreditRequirement extends BaseEntity {

    /** program_id */
    private Long programId;
    /** category_id */
    private Long categoryId;
    /** required_credits */
    private BigDecimal requiredCredits;
    /** elective_credits */
    private BigDecimal electiveCredits;
    /** remark */
    private String remark;
}
