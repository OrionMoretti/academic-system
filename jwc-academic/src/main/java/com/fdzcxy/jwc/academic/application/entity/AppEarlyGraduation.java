package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * app_early_graduation 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_early_graduation")
public class AppEarlyGraduation extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** 培养方案 */
    private Long programId;

    /** 期望毕业学期 */
    private Long expectedGraduationTermId;

    /** 申请时 GPA，校验 ≥ 3.5 */
    private BigDecimal gpaSnapshot;

    /** 已修学分 */
    private BigDecimal earnedCredits;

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
}
