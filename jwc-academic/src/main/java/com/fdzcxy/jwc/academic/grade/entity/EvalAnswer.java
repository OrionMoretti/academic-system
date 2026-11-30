package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * eval_answer 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("eval_answer")
public class EvalAnswer extends BaseEntity {

    /** 评教记录 */
    private Long recordId;

    /** 题目 */
    private Long questionId;

    /** 评分 */
    private BigDecimal score;

    /** 主观/选项答案 */
    private String answerText;

    /** 备注 */
    private String remark;
}
