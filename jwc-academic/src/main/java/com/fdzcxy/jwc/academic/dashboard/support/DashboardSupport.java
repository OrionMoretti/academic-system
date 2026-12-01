package com.fdzcxy.jwc.academic.dashboard.support;

import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 模块 13 数据看板支撑组件。
 *
 * <p>看板只读、跨表聚合，SQL 集中在 {@code DashboardService} 中；
 * 本组件负责识别当前登录人、角色与数据范围，避免每个查询重复解析 JWT。</p>
 */
@Component
@RequiredArgsConstructor
public class DashboardSupport {

    private final JdbcTemplate jdbc;

    public LoginUser loginUser() {
        return SecurityUtils.getLoginUser();
    }

    public Long userId() {
        return loginUser().getUserId();
    }

    public String userType() {
        return loginUser().getUserType();
    }

    public List<String> roles() {
        List<String> roles = loginUser().getRoles();
        return roles == null ? List.of() : roles;
    }

    public boolean hasRole(String role) {
        return roles().contains(role);
    }

    public boolean isAdmin() {
        return hasRole("SUPER_ADMIN") || hasRole("ADMIN") || hasRole("ACADEMIC_ADMIN")
                || hasRole("ACADEMIC");
    }

    public boolean isSecretary() {
        return hasRole("DEPT_SECRETARY") || hasRole("SECRETARY");
    }

    public boolean isStudent() {
        return "STUDENT".equalsIgnoreCase(userType()) || hasRole("STUDENT");
    }

    public boolean isTeacher() {
        return "TEACHER".equalsIgnoreCase(userType()) || hasRole("TEACHER");
    }

    /** 当前账号所属院系；管理员也可能有 dept_id，但只有系部角色才用它做数据范围。 */
    public Long deptId() {
        List<Long> rows = jdbc.queryForList(
                "SELECT dept_id FROM sys_user WHERE id = ? AND deleted = 0", Long.class, userId());
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 当前登录账号对应的学生主键；非学生返回 null。 */
    public Long studentId() {
        List<Long> rows = jdbc.queryForList(
                "SELECT id FROM base_student WHERE user_id = ? AND deleted = 0", Long.class, userId());
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 当前登录账号对应的教师主键；非教师返回 null。 */
    public Long teacherId() {
        List<Long> rows = jdbc.queryForList(
                "SELECT id FROM base_teacher WHERE user_id = ? AND deleted = 0", Long.class, userId());
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 当前学期名称，没有当前学期时返回“当前学期”。 */
    public String currentTermName() {
        List<String> rows = jdbc.queryForList(
                "SELECT term_code FROM base_term WHERE is_current = 1 AND deleted = 0 LIMIT 1",
                String.class);
        return rows.isEmpty() ? "当前学期" : rows.get(0);
    }

    public Long currentTermId() {
        List<Long> rows = jdbc.queryForList(
                "SELECT id FROM base_term WHERE is_current = 1 AND deleted = 0 LIMIT 1", Long.class);
        return rows.isEmpty() ? null : rows.get(0);
    }
}