package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * app_bank_account_change 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_bank_account_change")
public class AppBankAccountChange extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** 原开户行 */
    private String oldBankName;

    /** 原卡号，AES 加密 */
    private String oldAccountNo;

    /** 新开户行 */
    private String newBankName;

    /** 新卡号，AES 加密 */
    private String newAccountNo;

    /** 变动原因 */
    private String reason;

    /** 银行卡复印件 */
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
