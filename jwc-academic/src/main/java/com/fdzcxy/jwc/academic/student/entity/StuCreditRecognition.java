package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** stu_credit_recognition entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_credit_recognition")
public class StuCreditRecognition extends BaseEntity {

    /** 学生 */
    private Long studentId;

    /** TRANSFER 转专业 / COMPETITION 竞赛 / VETERAN 退伍免修 / EXEMPTION 免修 / SUBSTITUTION 类别替代 / OTHER */
    private String sourceType;

    /** 来源单据类型 */
    private String sourceRefType;

    /** 来源单据 ID */
    private Long sourceRefId;

    /** 认定对应课程；竞赛等无课程时为空 */
    private Long courseId;

    /** 计入课程类别 */
    private Long categoryId;

    /** 认定学分 */
    private BigDecimal credits;

    /** 认定项目名称 */
    private String title;

    /** 计入学期 */
    private Long recognitionTermId;

    /** PENDING / APPROVED / REJECTED */
    private String status;

    /** 审批流实例 */
    private Long wfInstanceId;

    /** 备注 */
    private String remark;
}
