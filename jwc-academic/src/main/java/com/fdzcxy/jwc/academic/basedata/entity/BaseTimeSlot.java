package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_time_slot 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_time_slot")
public class BaseTimeSlot extends BaseEntity {

    /** slot_code */
    private String slotCode;
    /** day_of_week */
    private Integer dayOfWeek;
    /** section_start */
    private Integer sectionStart;
    /** section_end */
    private Integer sectionEnd;
    /** start_time */
    private LocalTime startTime;
    /** end_time */
    private LocalTime endTime;
    /** slot_type */
    private String slotType;
    /** sort_no */
    private Integer sortNo;
    /** status */
    private Integer status;
}
