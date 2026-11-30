package com.fdzcxy.jwc.academic.competition.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 竞赛报名记录。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("comp_registration")
public class CompRegistration extends BaseEntity {

    private Long competitionId;

    private Long studentId;

    private String teamName;

    /** LEADER / MEMBER / INDIVIDUAL */
    private String teamRole;

    private Long advisorTeacherId;

    private String contactPhone;

    /** PENDING / APPROVED / REJECTED / CANCELED */
    private String status;

    private LocalDateTime applyTime;

    private Long auditBy;

    private LocalDateTime auditTime;

    private String remark;
}