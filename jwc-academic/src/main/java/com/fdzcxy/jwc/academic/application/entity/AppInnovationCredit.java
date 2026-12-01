package com.fdzcxy.jwc.academic.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * app_innovation_credit 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_innovation_credit")
public class AppInnovationCredit extends BaseEntity implements ApplicationForm {

    /** 申请单号 */
    private String applyNo;

    /** 学生 */
    private Long studentId;

    /** COMPETITION 竞赛 / PROJECT 项目 / PATENT 专利 / PAPER 论文 / OTHER */
    private String sourceType;

    /** 来源记录 ID（如获奖记录） */
    private Long sourceRefId;

    /** 成果名称 */
    private String title;

    /** 申请认定学分 */
    private BigDecimal credits;

    /** 认定后课程类别 */
    private Long categoryId;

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
