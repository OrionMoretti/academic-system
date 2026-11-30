package com.fdzcxy.jwc.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fdzcxy.jwc.system.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
}