package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * eval_question 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("eval_question")
public class EvalQuestion extends BaseEntity {

    /** 评教任务 */
    private Long taskId;

    /** 题号 */
    private Integer questionNo;

    /** 题干 */
    private String questionText;

    /** SCORE 评分 / SINGLE 单选 / TEXT 主观 */
    private String questionType;

    /** 满分（评分题） */
    private BigDecimal maxScore;

    /** 排序 */
    private Integer sortNo;

    /** 是否必答 */
    private Integer required;

    /** 备注 */
    private String remark;
}
