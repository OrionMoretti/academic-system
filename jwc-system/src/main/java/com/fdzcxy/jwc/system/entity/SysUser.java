package com.fdzcxy.jwc.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 系统用户。学生/教师的业务档案分别在 base_student / base_teacher，本表只负责登录与身份。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
public class SysUser extends BaseEntity {

    private String username;
    private String password;
    private String realName;
    /** ADMIN / TEACHER / STUDENT / OTHER */
    private String userType;
    private Long deptId;
    private String phone;
    private String email;
    private Integer gender;
    private String avatar;
    /** 1 正常 / 0 停用 */
    private Integer status;
    private Integer loginFailCount;
    private LocalDateTime lockUntil;
    private LocalDateTime lastLoginTime;
    private LocalDateTime pwdUpdateTime;
    private String remark;
}