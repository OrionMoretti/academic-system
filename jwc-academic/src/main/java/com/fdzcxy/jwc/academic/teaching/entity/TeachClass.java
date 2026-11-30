package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_class 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_class")
public class TeachClass extends BaseEntity {

    /** 开课计划 ID */
    private Long planId;

    /** 教学班编号，如 `2025-2026-1-SE301-01` */
    private String classCode;

    /** 教学班名称 */
    private String className;

    /** 课程 */
    private Long courseId;

    /** 学期 */
    private Long termId;

    /** 开课院系 */
    private Long deptId;

    /** NORMAL 正常 / RETAKE 重修 / MINOR 辅修 / MICRO 微专业 / ENGLISH_REPLACE 英语替换 */
    private String classType;

    /** 学分快照 */
    private BigDecimal credit;

    /** 总学时 */
    private Integer totalHours;

    /** 容量 */
    private Integer capacity;

    /** 已选人数（受控冗余，选课/退选同事务维护） */
    private Integer selectedCount;

    /** 主讲教师 */
    private Long mainTeacherId;

    /** 校区 */
    private String campus;

    /** OPEN 可选 / CLOSED 关闭 / CANCELED 停开 */
    private String status;

    /** 乐观锁版本号 */
    private Integer version;

    /** 备注 */
    private String remark;
}
