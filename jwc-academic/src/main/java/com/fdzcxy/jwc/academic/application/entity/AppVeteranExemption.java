package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * app_veteran_exemption 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_veteran_exemption")
public class AppVeteranExemption extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** 申请免修课程 */
    private Long courseId;

    /** 入伍日期 */
    private LocalDate enlistmentDate;

    /** 退役日期 */
    private LocalDate dischargeDate;

    /** 退伍证明 */
    private Long certificateFileId;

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
