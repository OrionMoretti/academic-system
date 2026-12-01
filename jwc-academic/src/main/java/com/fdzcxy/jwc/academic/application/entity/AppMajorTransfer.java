package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * app_major_transfer 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_major_transfer")
public class AppMajorTransfer extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** 原专业 */
    private Long fromMajorId;

    /** 目标专业 */
    private Long toMajorId;

    /** 原行政班 */
    private Long fromClassId;

    /** 目标行政班，审批通过时确定 */
    private Long toClassId;

    /** 生效学期 */
    private Long effectiveTermId;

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
