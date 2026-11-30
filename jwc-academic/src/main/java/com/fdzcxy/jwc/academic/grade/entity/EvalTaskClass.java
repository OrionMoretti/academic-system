package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * eval_task_class 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("eval_task_class")
public class EvalTaskClass extends BaseEntity {

    /** 评教任务 */
    private Long taskId;

    /** 教学班 */
    private Long classId;

    /** 被评教师 */
    private Long teacherId;

    /** PENDING / FINISHED / CLOSED */
    private String status;

    /** 备注 */
    private String remark;
}
