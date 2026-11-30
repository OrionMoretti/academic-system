package com.fdzcxy.jwc.academic.grade.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * grade_record_log 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("grade_record_log")
public class GradeRecordLog extends BaseEntity {

    /** 成绩记录 */
    private Long gradeId;

    /** CREATE / UPDATE / SUBMIT / DEPT_AUDIT / ACADEMIC_AUDIT / REJECT / PUBLISH / CHANGE */
    private String action;

    /** 操作前快照 */
    private String beforeJson;

    /** 操作后快照 */
    private String afterJson;

    /** 操作人 */
    private Long operatorId;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** 备注/审核意见 */
    private String remark;
}
