package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * app_extend_study 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_extend_study")
public class AppExtendStudy extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** MAIN 主修延长 / MINOR 辅修延长 */
    private String extendType;

    /** 当前最长学习年限截止日 */
    private LocalDate currentMaxEndDate;

    /** 申请延长后的截止日 */
    private LocalDate requestedEndDate;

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
