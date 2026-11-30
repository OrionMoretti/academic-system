package com.fdzcxy.jwc.academic.exam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * exam_room 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("exam_room")
public class ExamRoom extends BaseEntity {

    /** 考试安排 */
    private Long examId;

    /** 教室 */
    private Long classroomId;

    /** 本考场座位数 */
    private Integer seatCount;

    /** 考场顺序 */
    private Integer roomOrder;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
