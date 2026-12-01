package com.fdzcxy.jwc.academic.rag.support;

import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 模块 15 RAG 支撑组件。
 *
 * <p>负责把登录人转换为“可检索范围”：学生只能看 PUBLIC/STUDENT，
 * 教师看 PUBLIC/TEACHER，管理员看全部；院系文档再叠加 dept_id 过滤。
 * 这样权限判断集中在检索入口，避免每个查询各写一套。</p>
 */
@Component
@RequiredArgsConstructor
public class RagSupport {

    private final JdbcTemplate jdbc;

    public LoginUser loginUser() {
        return SecurityUtils.getLoginUser();
    }

    public Long userId() {
        return loginUser().getUserId();
    }

    public String username() {
        return loginUser().getUsername();
    }

    public String userType() {
        return loginUser().getUserType();
    }

    public List<String> roles() {
        return loginUser().getRoles() == null ? List.of() : loginUser().getRoles();
    }

    public boolean hasRole(String role) {
        return roles().contains(role);
    }

    public boolean isAdmin() {
        return hasRole("SUPER_ADMIN") || hasRole("ADMIN") || hasRole("ACADEMIC_ADMIN")
                || hasRole("DEPT_SECRETARY") || hasRole("ACADEMIC") || hasRole("SECRETARY");
    }

    public boolean isStudent() {
        return "STUDENT".equalsIgnoreCase(userType()) || hasRole("STUDENT");
    }

    public boolean isTeacher() {
        return "TEACHER".equalsIgnoreCase(userType()) || hasRole("TEACHER");
    }

    /** 当前用户可检索的文档可见范围。 */
    public List<String> visibility() {
        if (isAdmin()) {
            return List.of("PUBLIC", "STUDENT", "TEACHER", "ADMIN");
        }
        if (isTeacher()) {
            return List.of("PUBLIC", "TEACHER");
        }
        return List.of("PUBLIC", "STUDENT");
    }

    /** 当前账号所属院系；用于院系文档过滤。 */
    public Long deptId() {
        List<Long> rows = jdbc.queryForList(
                "SELECT dept_id FROM sys_user WHERE id = ? AND deleted = 0", Long.class, userId());
        return rows.isEmpty() ? null : rows.get(0);
    }
}