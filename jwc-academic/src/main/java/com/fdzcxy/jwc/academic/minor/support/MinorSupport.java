package com.fdzcxy.jwc.academic.minor.support;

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
 * 模块 8 公共查询/转换工具。
 */
@Component
public class MinorSupport {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final JdbcTemplate jdbc;

    public MinorSupport(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 当前登录用户。 */
    public LoginUser loginUser() {
        return SecurityUtils.getLoginUser();
    }

    public Long userId() {
        return SecurityUtils.getUserId();
    }

    public boolean isAdmin() {
        LoginUser user = SecurityUtils.getLoginUser();
        String type = user.getUserType() == null ? "" : user.getUserType().toUpperCase(Locale.ROOT);
        if ("ADMIN".equals(type) || "ACADEMIC".equals(type) || "SECRETARY".equals(type)
                || "SUPER_ADMIN".equals(type) || "ACADEMIC_ADMIN".equals(type) || "DEPT_SECRETARY".equals(type)) {
            return true;
        }
        return SecurityUtils.hasRole("SUPER_ADMIN") || SecurityUtils.hasRole("ACADEMIC_ADMIN")
                || SecurityUtils.hasRole("DEPT_SECRETARY");
    }

    /** 当前登录学生档案；没有学生档案返回 40402。 */
    public Map<String, Object> student() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id, s.student_no, s.student_name, s.class_id, s.major_id, s.direction_id,
                       s.grade_year, s.study_form, s.enrollment_date, m.standard_duration,
                       m.graduation_credits, s.max_study_end_date, s.status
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

    /** 当前学期。 */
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

    /** 通用分页：countSql + dataSql，dataSql 不含 LIMIT。 */
    public Map<String, Object> page(String countSql, String dataSql, List<Object> args,
                                    Integer pageNum, Integer pageSize) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 100);
        Long total = jdbc.queryForObject(countSql, Long.class, args.toArray());
        List<Object> dataArgs = new ArrayList<>(args);
        String sql = dataSql + " LIMIT " + size + " OFFSET " + ((long) (num - 1) * size);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(sql, dataArgs.toArray())) {
            records.add(camel(row));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", records);
        result.put("total", total == null ? 0 : total);
        result.put("pageNum", num);
        result.put("pageSize", size);
        return result;
    }

    /** 读取规则参数；不存在时返回默认值。 */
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

    public static String nowText() {
        return LocalDateTime.now().format(DATE_TIME);
    }

    /** 生成申请单号：前缀 + 时间 + 随机数。 */
    public static String applyNo(String prefix) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return prefix + time + (int) (Math.random() * 900 + 100);
    }

    /** 表字段下划线转驼峰，供前端使用。 */
    public static Map<String, Object> camel(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            result.put(camel(entry.getKey()), entry.getValue());
        }
        return result;
    }

    public static String camel(String name) {
        if (name == null || name.indexOf('_') < 0) {
            return name;
        }
        StringBuilder sb = new StringBuilder();
        boolean upper = false;
        for (char c : name.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString();
    }

    /** 解析周次模式：ALL/ODD/EVEN 或 1-8,10-16。 */
    public static boolean overlapWeeks(String p1, int s1, int e1, String p2, int s2, int e2) {
        boolean[] a = weekMask(p1, s1, e1);
        boolean[] b = weekMask(p2, s2, e2);
        for (int i = 1; i <= 30; i++) {
            if (a[i] && b[i]) {
                return true;
            }
        }
        return false;
    }

    private static boolean[] weekMask(String pattern, int start, int end) {
        boolean[] mask = new boolean[31];
        int s = Math.max(1, start);
        int e = Math.min(30, end);
        String p = pattern == null ? "ALL" : pattern.trim().toUpperCase(Locale.ROOT);
        if ("ODD".equals(p) || "EVEN".equals(p)) {
            int parity = "ODD".equals(p) ? 1 : 0;
            for (int i = s; i <= e; i++) {
                if (i % 2 == parity) {
                    mask[i] = true;
                }
            }
            return mask;
        }
        if ("ALL".equals(p) || p.isEmpty()) {
            for (int i = s; i <= e; i++) {
                mask[i] = true;
            }
            return mask;
        }
        for (String part : p.split(",")) {
            String token = part.trim();
            if (token.isEmpty()) {
                continue;
            }
            if (token.contains("-")) {
                String[] pair = token.split("-", 2);
                int x = Integer.parseInt(pair[0].trim());
                int y = Integer.parseInt(pair[1].trim());
                for (int i = Math.max(s, Math.min(x, y)); i <= Math.min(e, Math.max(x, y)); i++) {
                    mask[i] = true;
                }
            } else {
                int x = Integer.parseInt(token);
                if (x >= s && x <= e) {
                    mask[x] = true;
                }
            }
        }
        return mask;
    }
}