package com.fdzcxy.jwc.academic.student.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** stu_major_history entity. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("stu_major_history")
public class StuMajorHistory extends BaseEntity {

    /** 学生 */
    private Long studentId;

    /** 专业 */
    private Long majorId;

    /** 方向 */
    private Long directionId;

    /** 行政班 */
    private Long classId;

    /** 生效学期 */
    private Long startTermId;

    /** 结束学期；空表示当前 */
    private Long endTermId;

    /** ENROLL 入学 / TRANSFER 转专业 / SPLIT 方向分流 / ADJUST 调整 */
    private String changeType;

    /** 对应申请单 ID */
    private Long changeRefId;

    /** 1 当前 / 0 历史 */
    private Integer status;

    /** 备注 */
    private String remark;
}
