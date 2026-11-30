package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_calendar 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_calendar")
public class BaseCalendar extends BaseEntity {

    /** term_id */
    private Long termId;
    /** calendar_date */
    private LocalDate calendarDate;
    /** week_no */
    private Integer weekNo;
    /** weekday */
    private Integer weekday;
    /** day_type */
    private String dayType;
    /** remark */
    private String remark;
}
