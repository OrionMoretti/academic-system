package com.fdzcxy.jwc.academic.warning.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 学业预警批次。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("warn_batch")
public class WarnBatch extends BaseEntity {

    /** 批次号，全局唯一 */
    private String batchNo;

    /** 学期 */
    private Long termId;

    /** 学年，如 2024-2025 */
    private String academicYear;

    /** SEMESTER 学期预警 / YEAR 学年预警 / TWO_YEAR 两学年累计预警 */
    private String batchType;

    /** 跑批开始 */
    private LocalDateTime startTime;

    /** 跑批结束 */
    private LocalDateTime endTime;

    /** RUNNING / FINISHED / FAILED */
    private String status;

    /** 阈值与规则参数快照 */
    private String ruleSnapshot;

    /** 参与计算学生数 */
    private Integer totalStudents;

    /** 命中预警人数（按学生去重） */
    private Integer warningCount;

    /** 操作人 */
    private Long operatorId;

    /** 失败原因 */
    private String errorMsg;

    /** 备注 */
    private String remark;
}