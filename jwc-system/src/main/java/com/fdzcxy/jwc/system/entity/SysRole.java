package com.fdzcxy.jwc.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色。data_scope 控制数据权限，本模块只读取角色编码用于 JWT 声明。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role")
public class SysRole extends BaseEntity {

    private String roleCode;
    private String roleName;
    private String dataScope;
    private Integer isBuiltin;
    private Integer sortNo;
    private Integer status;
    private String remark;
}