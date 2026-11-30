package com.fdzcxy.jwc.academic.competition.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 竞赛学分折算规则：竞赛类型 + 级别 + 奖项 -> 学分。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("comp_credit_rule")
public class CompCreditRule extends BaseEntity {

    private String competitionType;

    private String competitionLevel;

    private String awardLevel;

    private Long categoryId;

    private BigDecimal credit;

    private Integer effectiveYear;

    /** 1 启用 / 0 停用 */
    private Integer status;

    private String remark;
}