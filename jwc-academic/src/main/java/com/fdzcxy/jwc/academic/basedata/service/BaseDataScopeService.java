package com.fdzcxy.jwc.academic.basedata.service;

import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import com.fdzcxy.jwc.system.entity.SysUser;
import com.fdzcxy.jwc.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 基础数据行级权限。
 *
 * <p>超级管理员/教务管理员可看全校；系部教学秘书只能看本系及下级系部。
 * 当前 sys_dept.ancestors 存的是“0,1,2”这样的祖先路径，子部门判断用 FIND_IN_SET。
 * 这里不做复杂的数据权限框架，模块 14 再统一接入。</p>
 */
@Service
@RequiredArgsConstructor
public class BaseDataScopeService {

    private final SysUserMapper sysUserMapper;
    private final JdbcTemplate jdbcTemplate;

    /** 返回 null 表示全校可见；返回具体 deptId 表示只能看该系部。 */
    public Long scopeDeptIdFor(String deptField) {
        if (deptField == null) {
            return null;
        }
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null) {
            return null;
        }
        List<String> roles = user.getRoles() == null ? List.of() : user.getRoles();
        if (roles.contains("SUPER_ADMIN") || roles.contains("ACADEMIC_ADMIN")) {
            return null;
        }
        if (!roles.contains("DEPT_SECRETARY")) {
            return null;
        }
        SysUser dbUser = sysUserMapper.selectById(user.getUserId());
        if (dbUser == null || dbUser.getDeptId() == null) {
            return null;
        }
        return dbUser.getDeptId();
    }

    /** 判断目标部门是否在当前秘书可见范围内（本部门或后代部门）。 */
    public boolean canAccessDept(Long targetDeptId) {
        if (targetDeptId == null) {
            return false;
        }
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null) {
            return false;
        }
        List<String> roles = user.getRoles() == null ? List.of() : user.getRoles();
        if (roles.contains("SUPER_ADMIN") || roles.contains("ACADEMIC_ADMIN")) {
            return true;
        }
        SysUser dbUser = sysUserMapper.selectById(user.getUserId());
        if (dbUser == null || dbUser.getDeptId() == null) {
            return false;
        }
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_dept WHERE id = ? AND deleted = 0 AND (id = ? OR FIND_IN_SET(?, ancestors))",
                Long.class, targetDeptId, dbUser.getDeptId(), dbUser.getDeptId());
        return count != null && count > 0;
    }
}