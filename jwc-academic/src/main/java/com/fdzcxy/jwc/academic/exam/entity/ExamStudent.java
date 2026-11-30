package com.fdzcxy.jwc.academic.exam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/**
 * exam_student 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("exam_student")
public class ExamStudent extends BaseEntity {

    /** 考试安排 */
    private Long examId;

    /** 考场 */
    private Long roomId;

    /** 学生 */
    private Long studentId;

    /** 座位号 */
    private String seatNo;

    /** 准考证号 */
    private String admissionNo;

    /** NORMAL / ABSENT / DELAYED / CHEAT */
    private String examStatus;

    /** 考试卷面成绩（统考/补考用） */
    private BigDecimal score;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
