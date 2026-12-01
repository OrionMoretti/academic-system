package com.fdzcxy.jwc.academic.application.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 模块 9 公共查询与类型转换工具。
 *
 * <p>所有申请单/审批流代码共用该工具，避免各 handler 重复写 JDBC、分页、日期转换、
 * 角色判断与编号生成逻辑。</p>
 */
@Component
public class WorkflowSupport {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public WorkflowSupport(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public LoginUser loginUser() {
        return SecurityUtils.getLoginUser();
    }

    public Long userId() {
        return SecurityUtils.getUserId();
    }

    public String username() {
        LoginUser user = loginUser();
        return user == null ? "" : user.getUsername();
    }

    public List<String> roles() {
        LoginUser user = loginUser();
        return user == null || user.getRoles() == null ? List.of() : user.getRoles();
    }

    public boolean hasRole(String role) {
        return roles().stream().anyMatch(r -> r != null && r.equalsIgnoreCase(role));
    }

    public String userType() {
        LoginUser user = loginUser();
        return user == null || user.getUserType() == null ? "" : user.getUserType().toUpperCase(Locale.ROOT);
    }

    public boolean isAdmin() {
        String type = userType();
        return "ADMIN".equals(type) || "ACADEMIC".equals(type) || "SECRETARY".equals(type)
                || "SUPER_ADMIN".equals(type) || "ACADEMIC_ADMIN".equals(type) || "DEPT_SECRETARY".equals(type)
                || hasRole("SUPER_ADMIN") || hasRole("ACADEMIC_ADMIN") || hasRole("DEPT_SECRETARY");
    }

    public boolean isAcademicAdmin() {
        return hasRole("SUPER_ADMIN") || hasRole("ACADEMIC_ADMIN")
                || "ADMIN".equals(userType()) || "ACADEMIC".equals(userType())
                || "SUPER_ADMIN".equals(userType()) || "ACADEMIC_ADMIN".equals(userType());
    }

    public boolean isSecretary() {
        return hasRole("DEPT_SECRETARY") || "SECRETARY".equals(userType()) || "DEPT_SECRETARY".equals(userType());
    }

    /** 当前登录用户所属部门；学生优先取专业所属系，教职工取 sys_user.dept_id。 */
    public Long userDeptId() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT COALESCE(m.dept_id, u.dept_id) AS dept_id
                FROM sys_user u
                LEFT JOIN base_student s ON s.user_id = u.id AND s.deleted = 0
                LEFT JOIN base_major m ON m.id = s.major_id AND m.deleted = 0
                WHERE u.id = ? AND u.deleted = 0
                LIMIT 1
                """, userId());
        if (rows.isEmpty()) {
            return null;
        }
        return asLong(rows.get(0).get("dept_id"));
    }

    /** 当前登录学生档案；没有学生档案返回 40402。 */
    public Map<String, Object> student() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id, s.student_no, s.student_name, s.class_id, s.major_id, s.direction_id,
                       s.grade_year, s.study_form, s.enrollment_date, s.max_study_end_date, s.status,
                       m.dept_id, m.standard_duration, m.graduation_credits
                FROM base_student s
                JOIN base_major m ON m.id = s.major_id AND m.deleted = 0
                WHERE s.deleted = 0 AND s.user_id = ?
                LIMIT 1
                """, userId());
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        return camel(rows.get(0));
    }

    public Long studentId() {
        return asLong(student().get("id"));
    }

    public Long studentDeptId() {
        return asLong(student().get("deptId"));
    }

    public Map<String, Object> currentTerm() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, term_code, academic_year, term_no, start_date, end_date, teaching_weeks, is_current
                FROM base_term WHERE deleted = 0 AND is_current = 1
                ORDER BY id DESC LIMIT 1
                """);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.TERM_NOT_FOUND);
        }
        return camel(rows.get(0));
    }

    public Long currentTermId() {
        return asLong(currentTerm().get("id"));
    }

    /** 当前学生某学期的 GPA；无成绩返回 0。 */
    public BigDecimal gpa(Long studentId) {
        BigDecimal value = jdbc.queryForObject("""
                SELECT COALESCE(SUM(gr.grade_point * gr.credit) / NULLIF(SUM(gr.credit), 0), 0)
                FROM grade_record gr
                WHERE gr.deleted = 0 AND gr.student_id = ?
                  AND gr.status = 'PUBLISHED' AND gr.is_effective = 1
                  AND gr.score_mode <> 'TWO_LEVEL'
                """, BigDecimal.class, studentId);
        return value == null ? BigDecimal.ZERO : value.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    /** 通用分页，dataSql 不含 LIMIT；LIMIT/OFFSET 直接拼接，值均为 int，无注入风险。 */
    public Map<String, Object> page(String countSql, String dataSql, List<Object> args,
                                    Integer pageNum, Integer pageSize) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 100);
        Long total = jdbc.queryForObject(countSql, Long.class, args.toArray());
        String sql = dataSql + " LIMIT " + size + " OFFSET " + ((long) (num - 1) * size);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(sql, args.toArray())) {
            records.add(camel(row));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", records);
        result.put("total", total == null ? 0 : total);
        result.put("pageNum", num);
        result.put("pageSize", size);
        return result;
    }

    public String config(String key, String defaultValue) {
        List<String> rows = jdbc.queryForList(
                "SELECT config_value FROM sys_rule_config WHERE deleted = 0 AND config_key = ? LIMIT 1",
                String.class, key);
        return rows.isEmpty() || rows.get(0) == null ? defaultValue : rows.get(0);
    }

    public int configInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(config(key, String.valueOf(defaultValue)).trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    public BigDecimal configDecimal(String key, String defaultValue) {
        try {
            return new BigDecimal(config(key, defaultValue).trim());
        } catch (Exception e) {
            return new BigDecimal(defaultValue);
        }
    }

    public boolean configBool(String key, boolean defaultValue) {
        return Boolean.parseBoolean(config(key, String.valueOf(defaultValue)).trim());
    }

    public String applyNo(String prefix) {
        return prefix + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%03d", (int) (Math.random() * 1000));
    }

    public String instanceNo() {
        return applyNo("WF");
    }

    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static String camelKey(String key) {
        if (key == null || key.indexOf('_') < 0) {
            return key;
        }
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

    public static Map<String, Object> camel(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        row.forEach((k, v) -> result.put(camelKey(k), v));
        return result;
    }

    public static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        return Long.valueOf(String.valueOf(value));
    }

    public static long longVal(Object value) {
        Long v = asLong(value);
        return v == null ? 0L : v;
    }

    public static Integer asInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        return Integer.valueOf(String.valueOf(value));
    }

    public static int intVal(Object value) {
        Integer v = asInt(value);
        return v == null ? 0 : v;
    }

    public static BigDecimal decimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        return new BigDecimal(String.valueOf(value));
    }

    public static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    public static LocalDateTime dateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime dt) {
            return dt;
        }
        if (value instanceof java.sql.Timestamp ts) {
            return ts.toLocalDateTime();
        }
        String text = String.valueOf(value).trim();
        if (text.length() == 10) {
            return LocalDate.parse(text, DATE).atStartOfDay();
        }
        return LocalDateTime.parse(text, DATE_TIME);
    }

    public static LocalDate localDate(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDate d) {
            return d;
        }
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        return LocalDate.parse(String.valueOf(value).trim(), DATE);
    }

    public static String mask(String value) {
        if (value == null || value.length() <= 8) {
            return value == null ? "" : "****";
        }
        return value.substring(0, 4) + "****" + value.substring(value.length() - 4);
    }
}