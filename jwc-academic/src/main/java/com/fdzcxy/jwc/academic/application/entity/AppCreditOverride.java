package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * app_credit_override 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_credit_override")
public class AppCreditOverride extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** 学期 */
    private Long termId;

    /** 当前已选学分 */
    private BigDecimal currentCredits;

    /** 申请修读学分 */
    private BigDecimal requestedCredits;

    /** OVER_MAX 超上限 / UNDER_MIN 低于下限 */
    private String overrideType;

    /** 申请理由 */
    private String reason;

    /** PENDING / APPROVED / REJECTED / WITHDRAWN */
    private String status;

    /** 审批流实例 */
    private Long wfInstanceId;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 办结时间 */
    private LocalDateTime finishTime;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
