package com.fdzcxy.jwc.academic.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 学分账本缓存行。按学生+方案+类别唯一，由 CreditLedgerService 幂等重算。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_credit_ledger")
public class StuCreditLedger extends BaseEntity {

    private Long studentId;
    private Long programId;
    private Long categoryId;
    private BigDecimal requiredCredits;
    private BigDecimal earnedCredits;
    private BigDecimal studyingCredits;
    private BigDecimal recognizedCredits;
    private BigDecimal gapCredits;
    private LocalDateTime lastCalcTime;
    private Integer version;
    private String remark;
}