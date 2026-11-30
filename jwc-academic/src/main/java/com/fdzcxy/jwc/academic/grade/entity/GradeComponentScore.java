package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * grade_component_score 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("grade_component_score")
public class GradeComponentScore extends BaseEntity {

    /** 教学班 */
    private Long classId;

    /** 学生 */
    private Long studentId;

    /** USUAL / MIDTERM / EXPERIMENT / FINAL */
    private String componentType;

    /** 分项成绩；空表示未录 */
    private BigDecimal score;

    /** 录入教师 */
    private Long recordedBy;

    /** 录入时间 */
    private LocalDateTime recordedTime;

    /** 备注，如缓考/旷考标记 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
