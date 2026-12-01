package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * app_direction_split 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_direction_split")
public class AppDirectionSplit extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** 专业 */
    private Long majorId;

    /** 当前方向；未分流为空 */
    private Long currentDirectionId;

    /** 目标方向 */
    private Long targetDirectionId;

    /** 分流学期 */
    private Long studyTermId;

    /** 申请理由 */
    private String reason;

    /** 申请时 GPA */
    private BigDecimal gpaSnapshot;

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
