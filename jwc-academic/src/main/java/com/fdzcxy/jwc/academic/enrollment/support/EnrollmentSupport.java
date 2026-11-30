package com.fdzcxy.jwc.academic.enrollment.support;

import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 模块 4 选课通用支撑。
 *
 * <p>集中处理当前学生、当前学期、分页、类型转换与字段驼峰化，避免各 Service 重复写 SQL。
 * 学生身份一律从 JWT 取，绝不接受前端传入 studentId。</p>
 */
@Component
@RequiredArgsConstructor
public class EnrollmentSupport {

    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;

    public LoginUser loginUser() {
        return SecurityUtils.getLoginUser();
    }

    /** 当前登录学生档案；没有学生档案抛 40402。 */
    public Map<String, Object> student() {
        Long userId = SecurityUtils.getUserId();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id AS studentId, s.student_no AS studentNo, s.student_name AS studentName,
                       s.dept_id AS deptId, s.major_id AS majorId, s.direction_id AS directionId,
                       s.class_id AS classId, s.grade_year AS gradeYear, s.study_form AS studyForm,
                       s.study_status AS studyStatus,
                       m.annual_tuition AS annualTuition, m.standard_duration AS standardDuration,
                       m.graduation_credits AS graduationCredits
                FROM base_student s
                JOIN base_major m ON m.id = s.major_id AND m.deleted = 0
                WHERE s.user_id = ? AND s.deleted = 0 LIMIT 1
                """, userId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        return rows.get(0);
    }

    public Long studentId() {
        return asLong(student().get("studentId"));
    }

    public Map<String, Object> currentTerm() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, term_code AS termName, academic_year AS academicYear, term_no AS termNo,
                       start_date AS startDate, end_date AS endDate, teaching_weeks AS teachingWeeks,
                       is_current AS isCurrent
                FROM base_term WHERE deleted = 0 AND is_current = 1 ORDER BY id DESC LIMIT 1
                """);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.TERM_NOT_FOUND);
        }
        return rows.get(0);
    }

    public Long currentTermId() {
        return asLong(currentTerm().get("id"));
    }

    public boolean isAdmin() {
        List<String> roles = SecurityUtils.getLoginUser().getRoles();
        return roles != null && roles.stream().anyMatch(r ->
                "SUPER_ADMIN".equals(r) || "ACADEMIC_ADMIN".equals(r) || "DEPT_SECRETARY".equals(r)
                        || "ADMIN".equals(r) || "ACADEMIC".equals(r) || "SECRETARY".equals(r));
    }

    public PageResult<Map<String, Object>> page(String countSql, String dataSql, List<Object> args,
                                                long pageNum, long pageSize) {
        long page = Math.max(1, pageNum);
        long size = Math.min(Math.max(1, pageSize), 100);
        Long total = jdbc.queryForObject(countSql, Long.class, args.toArray());
        long offset = (page - 1) * size;
        List<Map<String, Object>> rows = jdbc.queryForList(
                dataSql + " LIMIT " + size + " OFFSET " + offset, args.toArray());
        return PageResult.of(rows, total == null ? 0 : total, page, size);
    }

    public Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (RuntimeException e) {
            return null;
        }
    }

    public long asLong(Object value, long defaultValue) {
        Long v = asLong(value);
        return v == null ? defaultValue : v;
    }

    public int asInt(Object value, int defaultValue) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    public BigDecimal decimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal d) {
            return d;
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        try {
            return new BigDecimal(value.toString());
        } catch (RuntimeException e) {
            return BigDecimal.ZERO;
        }
    }

    public String str(Map<String, Object> row, String key) {
        Object v = row.get(key);
        return v == null ? null : v.toString();
    }

    public Long longVal(Map<String, Object> row, String key) {
        return asLong(row.get(key));
    }

    public int intVal(Map<String, Object> row, String key, int defaultValue) {
        return asInt(row.get(key), defaultValue);
    }

    public LocalDateTime dateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime d) {
            return d;
        }
        if (value instanceof java.sql.Timestamp t) {
            return t.toLocalDateTime();
        }
        return LocalDateTime.parse(value.toString().replace('T', ' ').substring(0, 19), DATE_TIME);
    }

    public LocalDate localDate(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDate d) {
            return d;
        }
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        return LocalDate.parse(value.toString().substring(0, 10));
    }

    /** 生成随机 10 位小数，抽签排序用；落库后论文可复算。 */
    public BigDecimal randomNo() {
        return BigDecimal.valueOf(new java.security.SecureRandom().nextDouble())
                .setScale(10, java.math.RoundingMode.HALF_UP);
    }

    public String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}