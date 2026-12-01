package com.fdzcxy.jwc.academic.minor.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 辅修/微专业申请。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("minor_apply")
public class MinorApply extends BaseEntity {

    private String applyNo;
    private Long studentId;
    private Long programId;
    private String applyType;
    private BigDecimal gpaSnapshot;
    private String status;
    private Long wfInstanceId;
    private LocalDateTime applyTime;
    private LocalDateTime finishTime;
    private String remark;
}