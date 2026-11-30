package com.fdzcxy.jwc.academic.exam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * exam_unified_score 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("exam_unified_score")
public class ExamUnifiedScore extends BaseEntity {

    /** 学生 */
    private Long studentId;

    /** COMPUTER_LEVEL 计算机等级 / ENGLISH_LEVEL 英语等级 / OTHER */
    private String examType;

    /** 考试名称 */
    private String examName;

    /** 考试日期 */
    private LocalDate examDate;

    /** 分数 */
    private BigDecimal score;

    /** 等级结果 */
    private String levelResult;

    /** 证书编号 */
    private String certificateNo;

    /** 数据来源：IMPORT / MANUAL */
    private String source;

    /** VALID / INVALID */
    private String status;

    /** 备注 */
    private String remark;
}
