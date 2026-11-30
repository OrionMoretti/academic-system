package com.fdzcxy.jwc.academic.competition.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 竞赛获奖登记。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("comp_award")
public class CompAward extends BaseEntity {

    private Long competitionId;

    private Long studentId;

    private Long registrationId;

    /** FIRST / SECOND / THIRD / EXCELLENT */
    private String awardLevel;

    private String awardName;

    private LocalDate awardDate;

    private String certificateNo;

    private Long certificateFileId;

    /** PENDING / APPROVED / REJECTED */
    private String status;

    private Long auditBy;

    private LocalDateTime auditTime;

    private String remark;
}