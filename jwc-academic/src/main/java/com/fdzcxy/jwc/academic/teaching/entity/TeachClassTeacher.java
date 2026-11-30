package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_class_teacher 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_class_teacher")
public class TeachClassTeacher extends BaseEntity {

    /** 教学班 */
    private Long classId;

    /** 教师 */
    private Long teacherId;

    /** MAIN 主讲 / ASSISTANT 助教 / LAB 实验 */
    private String teacherRole;

    /** 授课学时 */
    private Integer teachHours;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
