package com.fdzcxy.jwc.academic.minor.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 延长修读申请。
 * extend_type=MINOR 表示辅修延长；MAIN 留给模块 10 的主修延长。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_extend_study")
public class AppExtendStudy extends BaseEntity {

    private String applyNo;
    private Long studentId;
    private String extendType;
    private LocalDate currentMaxEndDate;
    private LocalDate requestedEndDate;
    private String reason;
    private String status;
    private Long wfInstanceId;
    private LocalDateTime applyTime;
    private LocalDateTime finishTime;
    private String remark;
}