package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_course_plan 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_course_plan")
public class TeachCoursePlan extends BaseEntity {

    /** 开课计划编号 */
    private String planCode;

    /** 学期 */
    private Long termId;

    /** 课程 */
    private Long courseId;

    /** 开课院系 */
    private Long deptId;

    /** 面向培养方案 */
    private Long programId;

    /** 面向年级 */
    private Integer gradeYear;

    /** 面向专业 */
    private Long majorId;

    /** 面向方向 */
    private Long directionId;

    /** 预计教学班数 */
    private Integer expectedClassCount;

    /** 预计人数 */
    private Integer expectedStudents;

    /** DRAFT / SUBMITTED / APPROVED / CANCELED */
    private String status;

    /** 提交人 */
    private Long submitBy;

    /** 提交时间 */
    private LocalDateTime submitTime;

    /** 审核人 */
    private Long approveBy;

    /** 审核时间 */
    private LocalDateTime approveTime;

    /** 备注 */
    private String remark;
}
