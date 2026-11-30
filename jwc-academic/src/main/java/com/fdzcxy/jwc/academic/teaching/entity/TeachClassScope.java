package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_class_scope 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_class_scope")
public class TeachClassScope extends BaseEntity {

    /** 教学班 */
    private Long classId;

    /** CLASS 行政班 / MAJOR 专业 / DIRECTION 方向 / GRADE 年级 / STUDENT 指定学生 */
    private String scopeType;

    /** 范围对象 ID */
    private Long refId;

    /** 该范围是否必修（用于“必修优先”判断） */
    private Integer isRequired;

    /** 备注 */
    private String remark;
}
