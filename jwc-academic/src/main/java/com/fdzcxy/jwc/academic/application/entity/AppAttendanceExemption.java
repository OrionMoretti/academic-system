package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * app_attendance_exemption 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_attendance_exemption")
public class AppAttendanceExemption extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** 学期 */
    private Long termId;

    /** 教学班 */
    private Long classId;

    /** LISTEN_EXEMPT 免听 / PARTIAL_LISTEN 间听 / COURSE_EXEMPT 免修 */
    private String applyType;

    /** 理由 */
    private String reason;

    /** 申请时 GPA，校验是否 ≥ 2.5 */
    private BigDecimal gpaSnapshot;

    /** 选课冲突说明 */
    private String conflictDesc;

    /** 证明材料 */
    private Long attachmentFileId;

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
