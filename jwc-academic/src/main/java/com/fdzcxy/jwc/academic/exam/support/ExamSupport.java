package com.fdzcxy.jwc.academic.exam.support;

import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 考试模块公共支持：身份、查询、时间解析与编号生成。
 */
@Component
@RequiredArgsConstructor
public class ExamSupport {

    private final JdbcTemplate jdbc;
    private final GradeSupport gradeSupport;

    public boolean isAdmin() {
        return gradeSupport.isAdmin();
    }

    public Long userId() {
        return gradeSupport.userId();
    }

    public Long studentId() {
        return gradeSupport.studentId();
    }

    public Long teacherId() {
        return gradeSupport.teacherId();
    }

    public Long currentTermId() {
        return gradeSupport.currentTermId();
    }

    public Map<String, Object> classInfo(Long classId) {
        return gradeSupport.classInfo(classId);
    }

    public List<Map<String, Object>> list(String sql, Object... args) {
        return jdbc.queryForList(sql, args);
    }

    public Map<String, Object> first(String sql, Object... args) {
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    public String str(Object v) {
        return gradeSupport.str(v);
    }

    public long asLong(Object v, long def) {
        return gradeSupport.asLong(v, def);
    }

    public int asInt(Object v, int def) {
        return gradeSupport.asInt(v, def);
    }

    public java.math.BigDecimal decimal(Object v) {
        return gradeSupport.decimal(v);
    }

    public LocalDate date(String text) {
        if (text == null || text.isBlank()) {
            throw new BizException(ErrorCode.EXAM_TIME_INVALID);
        }
        try {
            return LocalDate.parse(text.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        } catch (Exception e) {
            throw new BizException(ErrorCode.EXAM_TIME_INVALID, "考试日期格式应为 yyyy-MM-dd");
        }
    }

    public LocalDate date(Object v) {
        return gradeSupport.date(v);
    }

    public LocalTime time(String text) {
        if (text == null || text.isBlank()) {
            throw new BizException(ErrorCode.EXAM_TIME_INVALID);
        }
        String t = text.trim();
        try {
            if (t.length() == 5) {
                return LocalTime.parse(t, DateTimeFormatter.ofPattern("HH:mm"));
            }
            return LocalTime.parse(t, DateTimeFormatter.ofPattern("HH:mm:ss"));
        } catch (Exception e) {
            throw new BizException(ErrorCode.EXAM_TIME_INVALID, "考试时间格式应为 HH:mm");
        }
    }

    public String hhmm(LocalTime time) {
        return time == null ? "" : time.format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    public String dateText(LocalDate date) {
        return date == null ? "" : date.format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    /** 生成业务编号：前缀 + 当前时间 + 4 位随机数，保证演示环境低并发下不重复。 */
    public String genNo(String prefix) {
        return prefix + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"))
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    /** 新考试默认座位数，初始为 0，设置考场后由考场座位合计回填。 */
    public int seatTotal(Long examId) {
        Long n = jdbc.queryForObject(
                "SELECT COALESCE(SUM(seat_count),0) FROM exam_room WHERE deleted=0 AND exam_id=?", Long.class, examId);
        return n == null ? 0 : n.intValue();
    }
}