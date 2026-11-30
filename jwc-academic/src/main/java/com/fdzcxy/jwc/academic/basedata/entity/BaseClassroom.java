package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_classroom 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_classroom")
public class BaseClassroom extends BaseEntity {

    /** building_id */
    private Long buildingId;
    /** room_no */
    private String roomNo;
    /** room_name */
    private String roomName;
    /** floor_no */
    private Integer floorNo;
    /** capacity */
    private Integer capacity;
    /** exam_capacity */
    private Integer examCapacity;
    /** room_type */
    private String roomType;
    /** equipment */
    private String equipment;
    /** status */
    private Integer status;
    /** remark */
    private String remark;
}
