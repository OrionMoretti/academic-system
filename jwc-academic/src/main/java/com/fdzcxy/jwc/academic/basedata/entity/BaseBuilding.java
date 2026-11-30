package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * base_building 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("base_building")
public class BaseBuilding extends BaseEntity {

    /** building_code */
    private String buildingCode;
    /** building_name */
    private String buildingName;
    /** campus */
    private String campus;
    /** address */
    private String address;
    /** floors */
    private Integer floors;
    /** status */
    private Integer status;
    /** remark */
    private String remark;
}
