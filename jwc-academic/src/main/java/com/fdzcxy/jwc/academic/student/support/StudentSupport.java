package com.fdzcxy.jwc.academic.student.support;

import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学籍模块公共支撑：当前用户、学生、学期、分页、配置与类型转换。
 */
@Component
public class StudentSupport {

    private final JdbcTemplate jdbc;

    public StudentSupport(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public LoginUser loginUser() {
        return SecurityUtils.getLoginUser();
    }

    public Long userId() {
        return loginUser().getUserId();
    }

    public List<String> roles() {
        LoginUser u = loginUser();
        return u == null || u.getRoles() == null ? List.of() : u.getRoles();
    }

    public boolean hasAnyRole(String... roleCodes) {
        List<String> mine = roles();
        for (String r : roleCodes) {
            if (mine.contains(r)) {
                return true;
            }
        }
        return false;
    }

    public boolean isAdmin() {
        return hasAnyRole("SUPER_ADMIN", "ACADEMIC_ADMIN", "DEPT_SECRETARY", "ADMIN", "ACADEMIC", "SECRETARY");
    }

    public Map<String, Object> student() {
        LoginUser user = loginUser();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.id AS studentId, s.student_no AS studentNo, s.student_name AS studentName, s.user_id AS userId, "
                        + "s.dept_id AS deptId, s.major_id AS majorId, s.direction_id AS directionId, s.class_id AS classId, "
                        + "s.grade_year AS gradeYear, s.study_form AS studyForm, s.study_status AS studyStatus, "
                        + "s.enrollment_date AS enrollmentDate, s.expected_graduation_date AS expectedGraduationDate, "
                        + "s.max_study_end_date AS maxStudyEndDate, s.id_card_no AS idCardNo, s.phone, s.email, "
                        + "s.bank_name AS bankName, s.bank_account AS bankAccount, s.guardian_phone AS guardianPhone, "
                        + "m.major_name AS majorName, m.standard_duration AS standardDuration, m.discipline_type AS disciplineType, "
                        + "m.graduation_credits AS graduationCredits "
                        + "FROM base_student s LEFT JOIN base_major m ON m.id = s.major_id "
                        + "WHERE s.deleted = 0 AND s.user_id = ? LIMIT 1", user.getUserId());
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.STUDENT_PROFILE_NOT_FOUND);
        }
        return rows.get(0);
    }

    public Long studentId() {
        return asLong(student().get("studentId"));
    }

    public Map<String, Object> studentById(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.*, m.major_name AS majorName, m.standard_duration AS standardDuration, "
                        + "m.discipline_type AS disciplineType, m.graduation_credits AS graduationCredits, "
                        + "d.dept_name AS deptName, c.class_name AS className "
                        + "FROM base_student s LEFT JOIN base_major m ON m.id = s.major_id "
                        + "LEFT JOIN sys_dept d ON d.id = s.dept_id LEFT JOIN base_class c ON c.id = s.class_id "
                        + "WHERE s.deleted = 0 AND s.id = ? LIMIT 1", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.STUDENT_PROFILE_NOT_FOUND);
        }
        return rows.get(0);
    }

    public Map<String, Object> currentTerm() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, term_code AS termCode, academic_year AS academicYear, term_no AS termNo, "
                        + "start_date AS startDate, end_date AS endDate, is_current AS isCurrent "
                        + "FROM base_term WHERE deleted = 0 AND is_current = 1 ORDER BY id DESC LIMIT 1");
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.TERM_NOT_ACTIVE);
        }
        return rows.get(0);
    }

    public Long currentTermId() {
        return asLong(currentTerm().get("id"));
    }

    public Map<String, Object> page(String countSql, String dataSql, List<Object> args, int pageNum, int pageSize) {
        Integer total = jdbc.queryForObject(countSql, Integer.class, args.toArray());
        int size = Math.max(1, Math.min(pageSize, 100));
        int num = Math.max(1, pageNum);
        List<Object> pageArgs = new java.util.ArrayList<>(args);
        String sql = dataSql + " LIMIT " + size + " OFFSET " + (long) (num - 1) * size;
        List<Map<String, Object>> rows = jdbc.queryForList(sql, pageArgs.toArray());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", rows);
        result.put("total", total == null ? 0 : total);
        result.put("pageNum", num);
        result.put("pageSize", size);
        return result;
    }

    public String config(String key, String def) {
        try {
            List<String> rows = jdbc.queryForList(
                    "SELECT config_value FROM sys_rule_config WHERE deleted = 0 AND config_key = ? "
                            + "AND effective_term_id IN (0, ?) ORDER BY effective_term_id DESC LIMIT 1",
                    String.class, key, currentTermId());
            return rows.isEmpty() ? def : rows.get(0);
        } catch (Exception e) {
            return def;
        }
    }

    public int configInt(String key, int def) {
        try {
            return Integer.parseInt(config(key, String.valueOf(def)));
        } catch (Exception e) {
            return def;
        }
    }

    public boolean configBool(String key, boolean def) {
        return Boolean.parseBoolean(config(key, String.valueOf(def)));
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
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }

    public BigDecimal decimal(Object v) {
        if (v == null) {
            return BigDecimal.ZERO;
        }
        if (v instanceof BigDecimal b) {
            return b;
        }
        if (v instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        try {
            return new BigDecimal(String.valueOf(v));
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    public String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    public LocalDate localDate(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof LocalDate d) {
            return d;
        }
        if (v instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        try {
            return LocalDate.parse(String.valueOf(v).substring(0, 10));
        } catch (Exception e) {
            return null;
        }
    }

    public LocalDateTime localDateTime(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof LocalDateTime d) {
            return d;
        }
        if (v instanceof Timestamp t) {
            return t.toLocalDateTime();
        }
        try {
            return LocalDateTime.parse(String.valueOf(v).replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }

    public Map<String, Object> camel(Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        row.forEach((k, v) -> out.put(camelKey(k), v));
        return out;
    }

    public String camelKey(String key) {
        if (key == null || key.indexOf('_') < 0) {
            return key;
        }
        StringBuilder sb = new StringBuilder();
        boolean upper = false;
        for (char c : key.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString();
    }

    public String mask(String value) {
        if (value == null || value.length() <= 6) {
            return value == null ? null : "******";
        }
        return value.substring(0, 3) + "******" + value.substring(value.length() - 3);
    }
}