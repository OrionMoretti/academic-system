package com.fdzcxy.jwc.academic.cms.support;

import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 模块 12 公共信息支撑组件。
 *
 * <p>职责：当前登录人信息、角色判断、简单分页、Map 驼峰转换、富文本安全过滤。
 * 不直接返回实体，所有列表/详情在 Service 中组装成 VO。</p>
 */
@Component
@RequiredArgsConstructor
public class CmsSupport {

    private static final Pattern DANGEROUS_TAG = Pattern.compile(
            "(?is)<(script|iframe|object|embed|style|form)[^>]*>.*?</\\1\\s*>");
    private static final Pattern EVENT_ATTR = Pattern.compile(
            "(?i)\\s+on[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)");
    private static final Pattern JS_PROTOCOL = Pattern.compile("(?i)javascript\\s*:");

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

    public String realName() {
        return loginUser().getRealName();
    }

    public String userType() {
        return loginUser().getUserType();
    }

    public List<String> roles() {
        return loginUser().getRoles() == null ? List.of() : loginUser().getRoles();
    }

    public boolean isAdmin() {
        return roles().contains("SUPER_ADMIN") || roles().contains("ADMIN")
                || roles().contains("ACADEMIC_ADMIN");
    }

    public boolean hasRole(String role) {
        return roles().contains(role);
    }

    public Long deptId() {
        List<Long> rows = jdbc.queryForList(
                "SELECT dept_id FROM sys_user WHERE id = ? AND deleted = 0", Long.class, userId());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<Long> roleIds() {
        return jdbc.queryForList(
                "SELECT role_id FROM sys_user_role WHERE user_id = ?", Long.class, userId());
    }

    /**
     * 通用分页：countSql 与 dataSql 由调用方拼接白名单条件，参数从 args 传入。
     * 返回 total 与 records（records 为原始 snake_case Map，调用方用 camel 转换）。
     */
    public Map<String, Object> page(String countSql, String dataSql, List<Object> args,
                                    int pageNum, int pageSize) {
        Long total = jdbc.queryForObject(countSql, Long.class, args.toArray());
        List<Object> dataArgs = new ArrayList<>(args);
        dataArgs.add(pageSize);
        dataArgs.add((long) (pageNum - 1) * pageSize);
        List<Map<String, Object>> records = jdbc.queryForList(dataSql + " LIMIT ? OFFSET ?",
                dataArgs.toArray());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total == null ? 0L : total);
        result.put("records", records);
        return result;
    }

    /** 把一行 snake_case 结果转为驼峰 key 的 Map。 */
    public Map<String, Object> camel(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (row == null) {
            return out;
        }
        row.forEach((k, v) -> out.put(camelKey(k), v));
        return out;
    }

    /** 列表批量转驼峰。 */
    public List<Map<String, Object>> camelList(List<Map<String, Object>> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            out.add(camel(row));
        }
        return out;
    }

    public String camelKey(String key) {
        StringBuilder sb = new StringBuilder();
        boolean upper = false;
        for (char c : key.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else if (upper) {
                sb.append(Character.toUpperCase(c));
                upper = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 基础 XSS 过滤：去掉危险标签、on* 事件属性与 javascript: 协议。 */
    public String sanitizeHtml(String html) {
        if (html == null || html.isEmpty()) {
            return html;
        }
        String result = DANGEROUS_TAG.matcher(html).replaceAll("");
        result = EVENT_ATTR.matcher(result).replaceAll("");
        result = JS_PROTOCOL.matcher(result).replaceAll("");
        return result;
    }

    public String str(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v == null ? null : String.valueOf(v);
    }

    public Long asLong(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }

    public Integer asInt(Object v) {
        Long n = asLong(v);
        return n == null ? null : n.intValue();
    }

    public LocalDateTime asDateTime(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof LocalDateTime dt) {
            return dt;
        }
        if (v instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        return null;
    }

    /** 将实体/Map 中可能为 null 的字符串安全返回。 */
    public String nvl(String v) {
        return v == null ? "" : v;
    }

    /** 用于把参数放入 SQL 占位符列表的小工具。 */
    public Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            map.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return map;
    }
}