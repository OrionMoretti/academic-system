package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_major_direction 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_major_direction")
public class BaseMajorDirection extends BaseEntity {

    /** major_id */
    private Long majorId;
    /** direction_code */
    private String directionCode;
    /** direction_name */
    private String directionName;
    /** status */
    private Integer status;
    /** sort_no */
    private Integer sortNo;
    /** remark */
    private String remark;
}
