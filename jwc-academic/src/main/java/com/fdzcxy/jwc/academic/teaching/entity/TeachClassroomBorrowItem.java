package com.fdzcxy.jwc.academic.teaching.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * teach_classroom_borrow_item 实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("teach_classroom_borrow_item")
public class TeachClassroomBorrowItem extends BaseEntity {

    /** 借用申请 ID */
    private Long borrowId;

    /** 教室 */
    private Long classroomId;

    /** 借用日期 */
    private LocalDate borrowDate;

    /** 开始节次 */
    private Integer startSection;

    /** 结束节次 */
    private Integer endSection;

    /** 开始时刻 */
    private LocalTime startTime;

    /** 结束时刻 */
    private LocalTime endTime;

    /** 备注 */
    private String remark;

    /** 逻辑删除生成列：有效行 1，删除/退选行 NULL，供唯一索引使用 */
    private Integer activeFlag;
}
