package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * eval_task 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("eval_task")
public class EvalTask extends BaseEntity {

    /** 学期 */
    private Long termId;

    /** MIDTERM 课程期中评议 / TEACHING_AWARD 课堂教学优秀奖学生评议 */
    private String taskType;

    /** 任务标题 */
    private String title;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** DRAFT / PUBLISHED / RUNNING / CLOSED */
    private String status;

    /** 是否匿名；1 是 / 0 否 */
    private Integer anonymous;

    /** 说明 */
    private String description;

    /** 备注 */
    private String remark;
}
