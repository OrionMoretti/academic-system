package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * eval_record 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("eval_record")
public class EvalRecord extends BaseEntity {

    /** 评教任务 */
    private Long taskId;

    /** 任务-教学班 */
    private Long taskClassId;

    /** 学生 */
    private Long studentId;

    /** 被评教师 */
    private Long teacherId;

    /** 评分合计 */
    private BigDecimal totalScore;

    /** 主观意见 */
    private String comment;

    /** 是否匿名 */
    private Integer anonymous;

    /** 提交时间 */
    private LocalDateTime submitTime;

    /** DRAFT / SUBMITTED */
    private String status;

    /** 备注 */
    private String remark;
}
