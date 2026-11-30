package com.fdzcxy.jwc.academic.competition.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 竞赛项目。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("comp_competition")
public class CompCompetition extends BaseEntity {

    private String competitionCode;

    private String competitionName;

    /** COLLEGE / MATH_MODEL / DISCIPLINE / OTHER */
    private String competitionType;

    /** SCHOOL / PROVINCIAL / NATIONAL */
    private String level;

    private String organizer;

    private LocalDateTime signStartTime;

    private LocalDateTime signEndTime;

    private LocalDate competitionDate;

    /** DRAFT / PUBLISHED / SIGNING / CLOSED / FINISHED */
    private String status;

    private String description;

    private Long attachmentFileId;

    private String remark;
}