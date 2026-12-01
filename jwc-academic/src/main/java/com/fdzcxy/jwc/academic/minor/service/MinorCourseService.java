package com.fdzcxy.jwc.academic.minor.service;

import com.fdzcxy.jwc.academic.minor.dto.MinorDtos;
import com.fdzcxy.jwc.academic.minor.support.MinorSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 辅修/微专业项目选课、退选与学分进度。
 */
@Service
public class MinorCourseService {

    private final MinorSupport support;
    private final JdbcTemplate jdbc;

    public MinorCourseService(MinorSupport support, JdbcTemplate jdbc) {
        this.support = support;
        this.jdbc = jdbc;
    }

    /** 项目课程及通过/在修/未修状态。 */
    public List<Map<String, Object>> myProgramCourses(Long applyId) {
        Map<String, Object> apply = requireMyApply(applyId);
        Map<String, Object> program = programOf(apply);
        Long studentId = MinorSupport.asLong(support.student().get("id"));
        Long termId = support.currentTermId();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT pc.id, pc.course_id, pc.term_no, pc.credit, pc.assess_type, pc.sort_no,
                       c.course_code, c.course_name, c.credit AS course_credit,
                       (SELECT COUNT(*) FROM grade_record g
                        WHERE g.deleted = 0 AND g.student_id = ? AND g.course_id = pc.course_id
                          AND g.status = 'PUBLISHED' AND g.is_effective = 1 AND g.is_pass = 1) AS passed_count,
                       (SELECT COUNT(*) FROM enroll_selection es
                        WHERE es.deleted = 0 AND es.student_id = ? AND es.course_id = pc.course_id
                          AND es.term_id = ? AND es.status = 'SELECTED') AS studying_count,
                       (SELECT COUNT(*) FROM grade_record g
                        WHERE g.deleted = 0 AND g.student_id = ? AND g.course_id = pc.course_id
                          AND g.status = 'PUBLISHED' AND g.is_effective = 1 AND g.is_pass = 0) AS failed_count
                FROM minor_program_course pc
                JOIN base_course c ON c.id = pc.course_id AND c.deleted = 0
                WHERE pc.deleted = 0 AND pc.program_id = ?
                ORDER BY pc.sort_no, pc.id
                """, studentId, studentId, termId, studentId, program.get("id"));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = MinorSupport.camel(row);
            long passed = MinorSupport.longVal(item.get("passedCount"));
            long studying = MinorSupport.longVal(item.get("studyingCount"));
            long failed = MinorSupport.longVal(item.get("failedCount"));
            item.put("status", passed > 0 ? "PASSED" : studying > 0 ? "STUDYING" : failed > 0 ? "FAILED" : "NOT_STARTED");
            result.add(item);
        }
        return result;
    }

    /** 可选的项目教学班：课程属于项目，class_type 匹配，当前学期 OPEN。 */
    public List<Map<String, Object>> selectableClasses(Long applyId) {
        Map<String, Object> apply = requireMyApply(applyId);
        Map<String, Object> program = programOf(apply);
        String type = "MICRO".equals(program.get("programType")) ? "MICRO" : "MINOR";
        Long termId = support.currentTermId();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT tc.id, tc.class_code, tc.class_name, tc.course_id, tc.class_type, tc.credit,
                       tc.capacity, tc.selected_count, tc.main_teacher_id, tc.status,
                       c.course_code, c.course_name,
                       (SELECT GROUP_CONCAT(CONCAT(ts.slot_code, ' 第', ts.section_start, '-', ts.section_end, '节')
                        ORDER BY ts.day_of_week, ts.section_start SEPARATOR '；')
                        FROM teach_schedule s
                        JOIN base_time_slot ts ON ts.id = s.time_slot_id AND ts.deleted = 0
                        WHERE s.deleted = 0 AND s.status = 1 AND s.class_id = tc.id) AS schedule_text
                FROM teach_class tc
                JOIN base_course c ON c.id = tc.course_id AND c.deleted = 0
                WHERE tc.deleted = 0 AND tc.term_id = ? AND tc.status = 'OPEN'
                  AND tc.class_type = ?
                  AND tc.course_id IN (SELECT course_id FROM minor_program_course
                                       WHERE deleted = 0 AND program_id = ?)
                ORDER BY tc.course_id, tc.id
                """, termId, type, program.get("id"));
        return rows.stream().map(MinorSupport::camel).toList();
    }

    /** 项目选课：DB 乐观锁 + 唯一键，先到先得。 */
    @Transactional
    public Long select(MinorDtos.SelectionCreateDTO dto) {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        Map<String, Object> apply = requireMyApply(dto.getApplyId());
        Map<String, Object> program = programOf(apply);
        String type = "MICRO".equals(program.get("programType")) ? "MICRO" : "MINOR";
        Long termId = support.currentTermId();

        List<Map<String, Object>> classes = jdbc.queryForList("""
                SELECT id, term_id, course_id, class_type, status, credit, capacity, selected_count, version
                FROM teach_class WHERE deleted = 0 AND id = ?
                """, dto.getClassId());
        if (classes.isEmpty()) {
            throw new BizException(ErrorCode.TEACH_CLASS_NOT_FOUND);
        }
        Map<String, Object> clazz = classes.get(0);
        if (!"OPEN".equals(clazz.get("status")) || !termId.equals(MinorSupport.asLong(clazz.get("term_id")))) {
            throw new BizException(ErrorCode.MINOR_CLASS_TYPE_INVALID, "教学班不在当前学期或未开放");
        }
        if (!type.equals(clazz.get("class_type"))) {
            throw new BizException(ErrorCode.MINOR_CLASS_TYPE_INVALID);
        }
        Long courseId = MinorSupport.asLong(clazz.get("course_id"));
        Long inProgram = jdbc.queryForObject("""
                SELECT COUNT(*) FROM minor_program_course
                WHERE deleted = 0 AND program_id = ? AND course_id = ?
                """, Long.class, program.get("id"), courseId);
        if (inProgram == null || inProgram == 0) {
            throw new BizException(ErrorCode.MINOR_COURSE_NOT_IN_PROGRAM);
        }
        Long selectedCourse = jdbc.queryForObject("""
                SELECT COUNT(*) FROM enroll_selection
                WHERE deleted = 0 AND student_id = ? AND course_id = ? AND term_id = ? AND status = 'SELECTED'
                """, Long.class, studentId, courseId, termId);
        if (selectedCourse != null && selectedCourse > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "该课程已选，不能重复选择");
        }
        if (hasTimeConflict(studentId, termId, dto.getClassId())) {
            throw new BizException(ErrorCode.SELECTION_TIME_CONFLICT);
        }
        BigDecimal credit = MinorSupport.decimal(clazz.get("credit"));
        if (support.configBool("minor.selection.count_in_credit_limit", true)) {
            BigDecimal used = jdbc.queryForObject("""
                    SELECT COALESCE(SUM(credits),0) FROM enroll_selection
                    WHERE deleted = 0 AND student_id = ? AND term_id = ? AND status = 'SELECTED'
                    """, BigDecimal.class, studentId, termId);
            BigDecimal max = support.configDecimal("selection.credits.max", "30");
            if (used != null && used.add(credit).compareTo(max) > 0) {
                throw new BizException(ErrorCode.SELECTION_CREDIT_MAX);
            }
        }
        int capacity = MinorSupport.intVal(clazz.get("capacity"));
        int selected = MinorSupport.intVal(clazz.get("selected_count"));
        if (selected >= capacity) {
            throw new BizException(ErrorCode.CONFLICT, "该教学班余量不足");
        }
        int version = MinorSupport.intVal(clazz.get("version"));
        int updated = jdbc.update("""
                UPDATE teach_class SET selected_count = selected_count + 1, version = version + 1
                WHERE id = ? AND selected_count < capacity AND version = ?
                """, dto.getClassId(), version);
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该教学班余量不足");
        }
        try {
            jdbc.update("""
                    INSERT INTO enroll_selection
                    (student_id, term_id, round_id, class_id, course_id, apply_type, status, credits,
                     selected_time, fee_status, source_apply_id, version, create_time, update_time, deleted)
                    VALUES (?, ?, NULL, ?, ?, 'MINOR', 'SELECTED', ?, NOW(), 'UNPAID', ?, 0, NOW(), NOW(), 0)
                    """, studentId, termId, dto.getClassId(), courseId, credit, dto.getApplyId());
            return jdbc.queryForObject("""
                    SELECT id FROM enroll_selection
                    WHERE deleted = 0 AND student_id = ? AND class_id = ? AND status = 'SELECTED'
                    ORDER BY id DESC LIMIT 1
                    """, Long.class, studentId, dto.getClassId());
        } catch (DataIntegrityViolationException e) {
            throw new BizException(ErrorCode.DUPLICATE, "该课程已选，不能重复选择");
        }
    }

    /** 项目退选：开课 2 周内直接退。 */
    @Transactional
    public void drop(Long selectionId) {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, class_id, term_id, status, apply_type FROM enroll_selection
                WHERE deleted = 0 AND id = ? AND student_id = ?
                """, selectionId, studentId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.MINOR_SELECTION_NOT_FOUND);
        }
        Map<String, Object> row = rows.get(0);
        if (!"MINOR".equals(row.get("apply_type"))) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!"SELECTED".equals(row.get("status"))) {
            throw new BizException(ErrorCode.BIZ_RULE, "当前选课记录不能退选");
        }
        Map<String, Object> term = support.currentTerm();
        LocalDate start = MinorSupport.localDate(term.get("start_date"));
        int days = support.configInt("minor.selection.withdraw_days", 14);
        if (start != null && LocalDate.now().isAfter(start.plusDays(days))) {
            throw new BizException(ErrorCode.SELECTION_WITHDRAW_EXPIRED);
        }
        jdbc.update("""
                UPDATE enroll_selection SET status = 'WITHDRAWN', withdrawn_time = NOW(), update_time = NOW()
                WHERE id = ? AND status = 'SELECTED'
                """, selectionId);
        jdbc.update("""
                UPDATE teach_class SET selected_count = GREATEST(selected_count - 1, 0), version = version + 1
                WHERE id = ?
                """, row.get("class_id"));
    }

    /** 我的项目选课。 */
    public List<Map<String, Object>> mySelections() {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT es.id, es.term_id, es.class_id, es.course_id, es.apply_type, es.status, es.credits,
                       es.selected_time, es.withdrawn_time, es.source_apply_id,
                       tc.class_code, tc.class_name, tc.class_type,
                       c.course_code, c.course_name,
                       p.program_name
                FROM enroll_selection es
                JOIN teach_class tc ON tc.id = es.class_id AND tc.deleted = 0
                JOIN base_course c ON c.id = es.course_id AND c.deleted = 0
                LEFT JOIN minor_apply a ON a.id = es.source_apply_id AND a.deleted = 0
                LEFT JOIN minor_program p ON p.id = a.program_id AND p.deleted = 0
                WHERE es.deleted = 0 AND es.student_id = ? AND es.apply_type = 'MINOR'
                ORDER BY es.id DESC
                """, studentId);
        return rows.stream().map(MinorSupport::camel).toList();
    }

    /** 学分进度。 */
    public Map<String, Object> progress(Long applyId) {
        Map<String, Object> apply = requireMyApply(applyId);
        Map<String, Object> program = programOf(apply);
        List<Map<String, Object>> courses = myProgramCourses(applyId);
        BigDecimal required = MinorSupport.decimal(program.get("requiredCredits"));
        BigDecimal passed = BigDecimal.ZERO;
        BigDecimal studying = BigDecimal.ZERO;
        for (Map<String, Object> course : courses) {
            BigDecimal credit = MinorSupport.decimal(course.get("credit"));
            String status = MinorSupport.str(course.get("status"));
            if ("PASSED".equals(status)) {
                passed = passed.add(credit);
            } else if ("STUDYING".equals(status)) {
                studying = studying.add(credit);
            }
        }
        BigDecimal gap = required.subtract(passed).subtract(studying).max(BigDecimal.ZERO);
        BigDecimal rate = required.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                : passed.multiply(BigDecimal.valueOf(100)).divide(required, 1, RoundingMode.HALF_UP);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("applyId", applyId);
        result.put("programId", program.get("id"));
        result.put("programName", program.get("programName"));
        result.put("programType", program.get("programType"));
        result.put("requiredCredits", required);
        result.put("earnedCredits", passed);
        result.put("studyingCredits", studying);
        result.put("gapCredits", gap);
        result.put("completionRate", rate);
        result.put("courses", courses);
        return result;
    }

    /** 校验申请是当前学生的且已通过。 */
    public Map<String, Object> requireMyApply(Long applyId) {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.id, a.student_id, a.program_id, a.apply_type, a.status,
                       p.program_code, p.program_name, p.program_type, p.required_credits,
                       p.gpa_threshold, p.status AS program_status
                FROM minor_apply a
                JOIN minor_program p ON p.id = a.program_id AND p.deleted = 0
                WHERE a.deleted = 0 AND a.id = ?
                """, applyId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.MINOR_APPLY_NOT_FOUND);
        }
        Map<String, Object> row = MinorSupport.camel(rows.get(0));
        if (!studentId.equals(MinorSupport.asLong(row.get("studentId")))) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!"APPROVED".equals(row.get("status"))) {
            throw new BizException(ErrorCode.MINOR_NOT_APPROVED);
        }
        return row;
    }

    private Map<String, Object> programOf(Map<String, Object> apply) {
        Map<String, Object> program = new LinkedHashMap<>();
        program.put("id", apply.get("programId"));
        program.put("programCode", apply.get("programCode"));
        program.put("programName", apply.get("programName"));
        program.put("programType", apply.get("programType"));
        program.put("requiredCredits", apply.get("requiredCredits"));
        program.put("gpaThreshold", apply.get("gpaThreshold"));
        program.put("status", apply.get("programStatus"));
        return program;
    }

    /** 时间冲突：同学期已选课程与候选班级存在相同时间片且周次重叠。 */
    private boolean hasTimeConflict(Long studentId, Long termId, Long classId) {
        List<Map<String, Object>> candidate = jdbc.queryForList("""
                SELECT time_slot_id, week_start, week_end, week_pattern
                FROM teach_schedule WHERE deleted = 0 AND status = 1 AND class_id = ?
                """, classId);
        if (candidate.isEmpty()) {
            return false;
        }
        List<Map<String, Object>> selected = jdbc.queryForList("""
                SELECT s.time_slot_id, s.week_start, s.week_end, s.week_pattern
                FROM teach_schedule s
                JOIN enroll_selection es ON es.class_id = s.class_id AND es.deleted = 0
                WHERE s.deleted = 0 AND s.status = 1 AND es.student_id = ? AND es.term_id = ?
                  AND es.status = 'SELECTED'
                """, studentId, termId);
        for (Map<String, Object> a : candidate) {
            for (Map<String, Object> b : selected) {
                if (MinorSupport.longVal(a.get("time_slot_id")) != MinorSupport.longVal(b.get("time_slot_id"))) {
                    continue;
                }
                if (MinorSupport.overlapWeeks(
                        MinorSupport.str(a.get("week_pattern")), MinorSupport.intVal(a.get("week_start")), MinorSupport.intVal(a.get("week_end")),
                        MinorSupport.str(b.get("week_pattern")), MinorSupport.intVal(b.get("week_start")), MinorSupport.intVal(b.get("week_end")))) {
                    return true;
                }
            }
        }
        return false;
    }
}