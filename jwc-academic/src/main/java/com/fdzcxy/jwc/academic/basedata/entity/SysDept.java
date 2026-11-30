package com.fdzcxy.jwc.academic.basedata.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * sys_dept 实体。字段与 sql/01_schema.sql 保持一致。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_dept")
public class SysDept extends BaseEntity {

    /** parent_id */
    private Long parentId;
    /** ancestors */
    private String ancestors;
    /** dept_code */
    private String deptCode;
    /** dept_name */
    private String deptName;
    /** dept_type */
    private String deptType;
    /** leader_name */
    private String leaderName;
    /** phone */
    private String phone;
    /** email */
    private String email;
    /** sort_no */
    private Integer sortNo;
    /** status */
    private Integer status;
    /** remark */
    private String remark;
}
