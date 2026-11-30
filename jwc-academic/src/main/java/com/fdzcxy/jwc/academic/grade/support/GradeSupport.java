package com.fdzcxy.jwc.academic.grade.support;

import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 成绩模块公共支持：登录身份、教学班权限、分页与类型转换。
 */
@Component
@RequiredArgsConstructor
public class GradeSupport {

    public static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final JdbcTemplate jdbc;

    public LoginUser user() {
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    public Long userId() {
        return user().getUserId();
    }

    public boolean isAdmin() {
        LoginUser user = user();
        return "ADMIN".equals(user.getUserType()) || "ACADEMIC".equals(user.getUserType())
                || "SECRETARY".equals(user.getUserType())
                || hasRole("SUPER_ADMIN") || hasRole("ACADEMIC_ADMIN") || hasRole("DEPT_SECRETARY");
    }

    public boolean isTeacher() {
        return "TEACHER".equals(user().getUserType()) || hasRole("TEACHER");
    }

    public boolean isStudent() {
        return "STUDENT".equals(user().getUserType()) || hasRole("STUDENT");
    }

    private boolean hasRole(String role) {
        return user().getRoles() != null && user().getRoles().contains(role);
    }

    public Long currentTermId() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id FROM base_term WHERE deleted=0 AND is_current=1 ORDER BY id DESC LIMIT 1");
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.BIZ_RULE, "未设置当前学期");
        }
        return asLong(rows.get(0).get("id"), 0L);
    }

    public Map<String, Object> term(Long termId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id,term_code,academic_year,term_no,start_date,end_date,teaching_weeks,is_current "
                        + "FROM base_term WHERE deleted=0 AND id=?", termId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.BIZ_RULE, "学期不存在");
        }
        return rows.get(0);
    }

    public Map<String, Object> classInfo(Long classId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT c.id class_id,c.class_code,c.class_name,c.course_id,c.term_id,c.dept_id,c.class_type,"
                        + "c.credit,c.total_hours,c.capacity,c.selected_count,c.main_teacher_id,c.status,"
                        + "co.course_code,co.course_name,co.score_mode,co.assess_type,co.credit course_credit,"
                        + "t.term_code,t.academic_year,dept.dept_name "
                        + "FROM teach_class c LEFT JOIN base_course co ON co.id=c.course_id "
                        + "LEFT JOIN base_term t ON t.id=c.term_id LEFT JOIN sys_dept dept ON dept.id=c.dept_id "
                        + "WHERE c.deleted=0 AND c.id=?", classId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.TEACH_CLASS_NOT_FOUND);
        }
        return rows.get(0);
    }

    public boolean canAccessClass(Long classId) {
        if (isAdmin()) {
            return true;
        }
        if (!isTeacher()) {
            return false;
        }
        Long teacherId = teacherId();
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM teach_class c LEFT JOIN teach_class_teacher tct "
                        + "ON tct.class_id=c.id AND tct.deleted=0 "
                        + "WHERE c.deleted=0 AND c.id=? AND (c.main_teacher_id=? OR tct.teacher_id=?)",
                Integer.class, classId, teacherId, teacherId);
        return n != null && n > 0;
    }

    public void assertClassAccess(Long classId) {
        if (!canAccessClass(classId)) {
            throw new BizException(ErrorCode.GRADE_NOT_OWNER);
        }
    }

    public Long teacherId() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id FROM base_teacher WHERE deleted=0 AND user_id=?", userId());
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.FORBIDDEN, "当前账号未关联教师档案");
        }
        return asLong(rows.get(0).get("id"), 0L);
    }

    public Long studentId() {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id FROM base_student WHERE deleted=0 AND user_id=?", userId());
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.FORBIDDEN, "当前账号未关联学生档案");
        }
        return asLong(rows.get(0).get("id"), 0L);
    }

    public Map<String, Object> student(Long studentId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.id student_id,s.student_no,s.student_name student_name,s.class_id,s.major_id,s.grade_year,"
                        + "s.study_form,m.major_name,cl.class_name,dept.dept_name "
                        + "FROM base_student s LEFT JOIN base_major m ON m.id=s.major_id "
                        + "LEFT JOIN base_class cl ON cl.id=s.class_id LEFT JOIN sys_dept dept ON dept.id=s.dept_id "
                        + "WHERE s.deleted=0 AND s.id=?", studentId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND, "学生不存在");
        }
        return rows.get(0);
    }

    public String config(String key, String defaultValue) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT config_value FROM sys_rule_config WHERE deleted=0 AND config_key=? "
                        + "AND status=1 ORDER BY effective_term_id DESC, id DESC LIMIT 1", key);
        return rows.isEmpty() || rows.get(0).get("config_value") == null
                ? defaultValue : String.valueOf(rows.get(0).get("config_value"));
    }

    public int configInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(config(key, String.valueOf(defaultValue)));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    public BigDecimal configDecimal(String key, BigDecimal defaultValue) {
        try {
            return new BigDecimal(config(key, defaultValue.toPlainString()));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    public <T> PageResult<T> page(String countSql, String dataSql, List<Object> args,
                                  long pageNum, long pageSize) {
        long pn = Math.max(1, pageNum);
        long ps = Math.min(100, Math.max(1, pageSize));
        Long total = jdbc.queryForObject(countSql, Long.class, args.toArray());
        long offset = (pn - 1) * ps;
        String sql = dataSql + " LIMIT " + ps + " OFFSET " + offset;
        List<Map<String, Object>> records = jdbc.queryForList(sql, args.toArray());
        @SuppressWarnings("unchecked")
        List<T> list = (List<T>) records;
        return PageResult.of(list, total == null ? 0 : total, pn, ps);
    }

    public List<Map<String, Object>> list(String sql, Object... args) {
        return jdbc.queryForList(sql, args);
    }

    public long asLong(Object v, long def) {
        if (v == null) return def;
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return def;
        }
    }

    public int asInt(Object v, int def) {
        if (v == null) return def;
        if (v instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(v));
        } catch (Exception e) {
            return def;
        }
    }

    public BigDecimal decimal(Object v) {
        if (v == null) return null;
        if (v instanceof BigDecimal b) return b;
        if (v instanceof Number n) return new BigDecimal(n.toString());
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return null;
        try {
            return new BigDecimal(s);
        } catch (Exception e) {
            return null;
        }
    }

    public BigDecimal decimal(Object v, BigDecimal def) {
        BigDecimal d = decimal(v);
        return d == null ? def : d;
    }

    public String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    public LocalDateTime dateTime(Object v) {
        if (v instanceof LocalDateTime dt) return dt;
        if (v instanceof Timestamp ts) return ts.toLocalDateTime();
        return null;
    }

    public LocalDate date(Object v) {
        if (v instanceof LocalDate d) return d;
        if (v instanceof java.sql.Date d) return d.toLocalDate();
        return null;
    }

    public String dtText(Object v) {
        LocalDateTime dt = dateTime(v);
        return dt == null ? "" : dt.format(DT);
    }

    public void log(Long gradeId, String action, String beforeJson, String afterJson, String remark) {
        jdbc.update("INSERT INTO grade_record_log(grade_id,action,before_json,after_json,operator_id,operate_time,remark) "
                        + "VALUES(?,?,?,?,?,NOW(),?)",
                gradeId, action, beforeJson, afterJson, userId(), remark);
    }

    public String batchNo(Long termId, Long classId) {
        return "GB" + termId + "-" + classId + "-"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
    }

    public String changeNo() {
        return "GC" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));
    }

    public static BigDecimal scale2(BigDecimal v) {
        return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
    }
}