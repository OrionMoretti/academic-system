package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * app_certificate_print 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_certificate_print")
public class AppCertificatePrint extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** ENROLLMENT 在读证明 / TRANSCRIPT 成绩单 / STATUS 学籍证明 */
    private String certificateType;

    /** ZH 中文 / EN 英文 */
    private String language;

    /** 份数 */
    private Integer copies;

    /** 用途 */
    private String purpose;

    /** SELF_PICKUP 自取 / MAIL 邮寄 */
    private String deliveryMode;

    /** 邮寄地址 */
    private String recipientAddress;

    /** PENDING / APPROVED / REJECTED / COMPLETED / WITHDRAWN */
    private String status;

    /** 审批流实例 */
    private Long wfInstanceId;

    /** 生成的 PDF 文件 */
    private Long fileId;

    /** 申请时间 */
    private LocalDateTime applyTime;

    /** 办结时间 */
    private LocalDateTime finishTime;

    /** 备注 */
    private String remark;
}
