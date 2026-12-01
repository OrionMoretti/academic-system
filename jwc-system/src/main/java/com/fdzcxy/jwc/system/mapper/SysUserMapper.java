package com.fdzcxy.jwc.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.system.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户查询。角色编码通过关联表一次查出，避免登录时 N+1。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    @Select("""
            SELECT r.role_code
            FROM sys_user_role ur
            JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 AND r.status = 1
            WHERE ur.user_id = #{userId} AND ur.deleted = 0
            ORDER BY r.sort_no, r.id
            """)
    List<String> selectRoleCodes(@Param("userId") Long userId);

    /** 角色名称，用户管理列表展示。 */
    @Select("""
            SELECT r.role_name FROM sys_user_role ur
            JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0
            WHERE ur.user_id = #{userId} AND ur.deleted = 0
            ORDER BY r.sort_no, r.id
            """)
    List<String> selectRoleNames(@Param("userId") Long userId);

    /** 用户已分配角色 ID，编辑用户时回显。 */
    @Select("SELECT role_id FROM sys_user_role WHERE user_id = #{userId} AND deleted = 0")
    List<Long> selectRoleIds(@Param("userId") Long userId);

    /** 院系名称。 */
    @Select("SELECT dept_name FROM sys_dept WHERE id = #{deptId}")
    String selectDeptName(@Param("deptId") Long deptId);

    /** 按业务角色编码统计启用用户数，用于保护最后一个超级管理员。 */
    @Select("""
            SELECT COUNT(*) FROM sys_user u
            JOIN sys_user_role ur ON ur.user_id = u.id AND ur.deleted = 0
            JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0
            WHERE u.deleted = 0 AND u.status = 1 AND r.role_code = #{roleCode}
            """)
    long countActiveUsersByRoleCode(@Param("roleCode") String roleCode);

    /** 管理员重置密码，避免 updateById 把其它字段覆盖。 */
    @Update("""
            UPDATE sys_user SET password = #{password}, pwd_update_time = #{pwdUpdateTime},
              update_time = NOW(), update_by = #{operatorId}
            WHERE id = #{userId} AND deleted = 0
            """)
    int updatePassword(@Param("userId") Long userId, @Param("password") String password,
                       @Param("pwdUpdateTime") LocalDateTime pwdUpdateTime,
                       @Param("operatorId") Long operatorId);
}