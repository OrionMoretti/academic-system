package com.fdzcxy.jwc.academic.exam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * exam_invigilator 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("exam_invigilator")
public class ExamInvigilator extends BaseEntity {

    /** 考试安排 */
    private Long examId;

    /** 考场 */
    private Long roomId;

    /** 监考教师 */
    private Long teacherId;

    /** CHIEF 主监考 / INVIGILATOR 监考 */
    private String role;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
