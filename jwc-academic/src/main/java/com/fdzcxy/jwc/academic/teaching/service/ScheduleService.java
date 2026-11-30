package com.fdzcxy.jwc.academic.teaching.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.entity.TeachSchedule;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachScheduleMapper;
import com.fdzcxy.jwc.academic.teaching.support.TeachingSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 排课服务：手工排课、批量排课、自动排课预览/落库、发布、课表查询与导出。
 */
@Service
public class ScheduleService {

    private final JdbcTemplate jdbc;
    private final TeachScheduleMapper scheduleMapper;
    private final ScheduleConflictDetector conflictDetector;
    private final AutoScheduler autoScheduler;

    public ScheduleService(JdbcTemplate jdbc, TeachScheduleMapper scheduleMapper,
                           ScheduleConflictDetector conflictDetector, AutoScheduler autoScheduler) {
        this.jdbc = jdbc;
        this.scheduleMapper = scheduleMapper;
        this.conflictDetector = conflictDetector;
        this.autoScheduler = autoScheduler;
    }

    public PageResult<Map<String, Object>> page(Long termId, Long classId, Long teacherId, Long classroomId,
                                                Long timeSlotId, String publishStatus, long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE s.deleted=0 AND s.status=1 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append(" AND s.term_id=? ");
            args.add(termId);
        }
        if (classId != null) {
            where.append(" AND s.class_id=? ");
            args.add(classId);
        }
        if (classroomId != null) {
            where.append(" AND s.classroom_id=? ");
            args.add(classroomId);
        }
        if (timeSlotId != null) {
            where.append(" AND s.time_slot_id=? ");
            args.add(timeSlotId);
        }
        if (publishStatus != null && !publishStatus.isBlank()) {
            where.append(" AND s.publish_status=? ");
            args.add(publishStatus);
        }
        if (teacherId != null) {
            where.append(" AND (c.main_teacher_id=? OR EXISTS (SELECT 1 FROM teach_class_teacher t " +
                    "WHERE t.deleted=0 AND t.class_id=c.id AND t.teacher_id=?)) ");
            args.add(teacherId);
            args.add(teacherId);
        }
        String from = " FROM teach_schedule s LEFT JOIN teach_class c ON c.id=s.class_id " +
                " LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_classroom r ON r.id=s.classroom_id " +
                " LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id LEFT JOIN base_teacher mt ON mt.id=c.main_teacher_id " +
                where;
        String countSql = "SELECT COUNT(*) " + from;
        String dataSql = "SELECT s.id, s.class_id AS classId, c.class_code AS classCode, c.class_name AS className, " +
                " co.course_name AS courseName, s.classroom_id AS classroomId, r.room_name AS roomName, " +
                " s.time_slot_id AS timeSlotId, ts.slot_code AS slotCode, ts.day_of_week AS dayOfWeek, " +
                " ts.section_start AS sectionStart, ts.section_end AS sectionEnd, s.week_start AS weekStart, " +
                " s.week_end AS weekEnd, s.week_pattern AS weekPattern, s.schedule_type AS scheduleType, " +
                " s.publish_status AS publishStatus, s.publish_time AS publishTime, mt.teacher_name AS mainTeacherName " +
                from + " ORDER BY ts.day_of_week, ts.section_start, s.id";
        return TeachingSupport.page(jdbc, countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.id, s.class_id AS classId, c.class_code AS classCode, c.class_name AS className, " +
                        " co.course_name AS courseName, s.classroom_id AS classroomId, r.room_name AS roomName, " +
                        " s.time_slot_id AS timeSlotId, ts.slot_code AS slotCode, ts.day_of_week AS dayOfWeek, " +
                        " ts.section_start AS sectionStart, ts.section_end AS sectionEnd, s.week_start AS weekStart, " +
                        " s.week_end AS weekEnd, s.week_pattern AS weekPattern, s.schedule_type AS scheduleType, " +
                        " s.publish_status AS publishStatus, s.remark " +
                        "FROM teach_schedule s LEFT JOIN teach_class c ON c.id=s.class_id " +
                        "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_classroom r ON r.id=s.classroom_id " +
                        "LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id WHERE s.id=? AND s.deleted=0", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        return TeachingSupport.camel(rows.get(0));
    }

    @Transactional
    public Long create(TeachingDtos.ScheduleSaveDTO dto) {
        validate(dto, null);
        TeachSchedule s = new TeachSchedule();
        s.setClassId(dto.getClassId());
        s.setTermId(conflictDetector.termOfClass(dto.getClassId()));
        s.setClassroomId(dto.getClassroomId());
        s.setTimeSlotId(dto.getTimeSlotId());
        s.setWeekStart(dto.getWeekStart() == null ? 1 : dto.getWeekStart());
        s.setWeekEnd(dto.getWeekEnd() == null ? 18 : dto.getWeekEnd());
        s.setWeekPattern(dto.getWeekPattern() == null ? "ALL" : dto.getWeekPattern());
        s.setScheduleType(dto.getScheduleType() == null ? "THEORY" : dto.getScheduleType());
        s.setStatus(1);
        s.setPublishStatus("DRAFT");
        s.setRemark(dto.getRemark());
        scheduleMapper.insert(s);
        return s.getId();
    }

    @Transactional
    public void update(Long id, TeachingDtos.ScheduleSaveDTO dto) {
        TeachSchedule s = scheduleMapper.selectById(id);
        if (s == null || Integer.valueOf(1).equals(s.getDeleted())) {
            throw new BizException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        validate(dto, id);
        s.setClassroomId(dto.getClassroomId());
        s.setTimeSlotId(dto.getTimeSlotId());
        s.setWeekStart(dto.getWeekStart() == null ? 1 : dto.getWeekStart());
        s.setWeekEnd(dto.getWeekEnd() == null ? 18 : dto.getWeekEnd());
        s.setWeekPattern(dto.getWeekPattern() == null ? "ALL" : dto.getWeekPattern());
        s.setScheduleType(dto.getScheduleType() == null ? "THEORY" : dto.getScheduleType());
        s.setRemark(dto.getRemark());
        scheduleMapper.updateById(s);
    }

    @Transactional
    public void delete(Long id) {
        TeachSchedule s = scheduleMapper.selectById(id);
        if (s == null || Integer.valueOf(1).equals(s.getDeleted())) {
            throw new BizException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        scheduleMapper.deleteById(id);
    }

    @Transactional
    public int batch(List<TeachingDtos.ScheduleSaveDTO> schedules) {
        int count = 0;
        for (TeachingDtos.ScheduleSaveDTO dto : schedules) {
            create(dto);
            count++;
        }
        return count;
    }

    public Map<String, Object> conflicts(TeachingDtos.ConflictQueryDTO dto) {
        return conflictDetector.detect(dto);
    }

    public Map<String, Object> auto(TeachingDtos.AutoRequestDTO dto) {
        return autoScheduler.schedule(dto);
    }

    @Transactional
    public int autoCommit(TeachingDtos.AutoCommitDTO dto) {
        if (dto.getAssignments() == null) {
            return 0;
        }
        int count = 0;
        for (TeachingDtos.AutoAssignmentDTO assignment : dto.getAssignments()) {
            TeachingDtos.ScheduleSaveDTO save = new TeachingDtos.ScheduleSaveDTO();
            save.setClassId(assignment.getClassId());
            save.setClassroomId(assignment.getClassroomId());
            save.setTimeSlotId(assignment.getTimeSlotId());
            save.setWeekStart(assignment.getWeekStart());
            save.setWeekEnd(assignment.getWeekEnd());
            save.setWeekPattern(assignment.getWeekPattern());
            save.setScheduleType(assignment.getScheduleType());
            create(save);
            count++;
        }
        return count;
    }

    @Transactional
    public int publish(TeachingDtos.PublishDTO dto) {
        Long classCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM teach_class WHERE deleted=0 AND status='OPEN' AND term_id=?",
                Long.class, dto.getTermId());
        if (classCount == null || classCount == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前学期没有可发布的教学班");
        }
        Long unscheduled = jdbc.queryForObject(
                "SELECT COUNT(*) FROM teach_class c WHERE c.deleted=0 AND c.status='OPEN' AND c.term_id=? " +
                        " AND NOT EXISTS (SELECT 1 FROM teach_schedule s WHERE s.deleted=0 AND s.status=1 AND s.class_id=c.id)",
                Long.class, dto.getTermId());
        if (unscheduled != null && unscheduled > 0) {
            throw new BizException(ErrorCode.SCHEDULE_STATUS, "还有 " + unscheduled + " 个教学班未排课，不能发布");
        }
        int updated = jdbc.update(
                "UPDATE teach_schedule SET publish_status='PUBLISHED', publish_time=NOW(), update_time=NOW() " +
                        "WHERE deleted=0 AND status=1 AND term_id=?", dto.getTermId());
        return updated;
    }

    @Transactional
    public int unpublish(Long termId) {
        Long selections = jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_selection WHERE deleted=0 AND term_id=? AND status='SELECTED'",
                Long.class, termId);
        if (selections != null && selections > 0) {
            throw new BizException(ErrorCode.PUBLISH_FORBIDDEN);
        }
        return jdbc.update("UPDATE teach_schedule SET publish_status='DRAFT', publish_time=NULL, update_time=NOW() " +
                "WHERE deleted=0 AND term_id=?", termId);
    }

    public List<Map<String, Object>> teacherSchedules(Long teacherId, Long termId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT s.id, s.class_id AS classId, c.class_code AS classCode, c.class_name AS className, " +
                        " co.course_name AS courseName, s.classroom_id AS classroomId, r.room_name AS roomName, " +
                        " s.time_slot_id AS timeSlotId, ts.slot_code AS slotCode, ts.day_of_week AS dayOfWeek, " +
                        " ts.section_start AS sectionStart, ts.section_end AS sectionEnd, s.week_start AS weekStart, " +
                        " s.week_end AS weekEnd, s.week_pattern AS weekPattern, s.publish_status AS publishStatus " +
                        "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id " +
                        "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_classroom r ON r.id=s.classroom_id " +
                        "LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id " +
                        "WHERE s.deleted=0 AND s.status=1 AND (? IS NULL OR s.term_id=?) AND " +
                        " (c.main_teacher_id=? OR EXISTS (SELECT 1 FROM teach_class_teacher t " +
                        " WHERE t.deleted=0 AND t.class_id=c.id AND t.teacher_id=?)) " +
                        "ORDER BY ts.day_of_week, ts.section_start",
                termId, termId, teacherId, teacherId));
    }

    public List<Map<String, Object>> classroomSchedules(Long classroomId, Long termId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT s.id, s.class_id AS classId, c.class_code AS classCode, co.course_name AS courseName, " +
                        " s.time_slot_id AS timeSlotId, ts.slot_code AS slotCode, ts.day_of_week AS dayOfWeek, " +
                        " s.week_start AS weekStart, s.week_end AS weekEnd, s.week_pattern AS weekPattern " +
                        "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id " +
                        "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id " +
                        "WHERE s.deleted=0 AND s.status=1 AND s.classroom_id=? AND (? IS NULL OR s.term_id=?) " +
                        "ORDER BY ts.day_of_week, ts.section_start", classroomId, termId, termId));
    }

    public Map<String, Object> publishStatus(Long termId) {
        List<Map<String, Object>> rows = TeachingSupport.camel(jdbc.queryForList(
                "SELECT publish_status AS publishStatus, COUNT(*) AS count FROM teach_schedule " +
                        "WHERE deleted=0 AND status=1 AND term_id=? GROUP BY publish_status", termId));
        long total = 0L;
        long published = 0L;
        long draft = 0L;
        for (Map<String, Object> row : rows) {
            long count = TeachingSupport.asLong(row.get("count"), 0L);
            total += count;
            String status = String.valueOf(row.get("publishStatus"));
            if ("PUBLISHED".equals(status)) {
                published += count;
            } else if ("DRAFT".equals(status)) {
                draft += count;
            }
        }
        Long unplanned = jdbc.queryForObject(
                "SELECT COUNT(*) FROM teach_class c WHERE c.deleted=0 AND c.status='OPEN' AND c.term_id=? " +
                        "AND NOT EXISTS (SELECT 1 FROM teach_schedule s WHERE s.deleted=0 AND s.status=1 " +
                        "AND s.class_id=c.id AND s.term_id=c.term_id)", Long.class, termId);
        List<LocalDateTime> publishTimes = jdbc.queryForList(
                "SELECT MAX(publish_time) FROM teach_schedule WHERE deleted=0 AND status=1 AND term_id=? " +
                        "AND publish_status='PUBLISHED'", LocalDateTime.class, termId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("termId", termId);
        result.put("totalCount", total);
        result.put("publishedCount", published);
        result.put("draftCount", draft);
        result.put("unplannedClassCount", unplanned == null ? 0L : unplanned);
        result.put("publishTime", publishTimes.isEmpty() ? null : publishTimes.get(0));
        return result;
    }

    /**
     * 学生/教师端周课表：只有 PUBLISHED 的排课才返回给学生；教师可看自己的全部。
     */
    public Map<String, Object> weeks(Long termId, Long teacherId, Long studentId) {
        Long actualTerm = termId == null ? TeachingSupport.currentTermId(jdbc) : termId;
        Map<String, Object> term = jdbc.queryForMap(
                "SELECT id, term_code AS termCode, academic_year AS academicYear, start_date AS startDate, " +
                        "teaching_weeks AS teachingWeeks FROM base_term WHERE id=? AND deleted=0", actualTerm);
        List<Object> args = new ArrayList<>();
        args.add(actualTerm);
        StringBuilder sql = new StringBuilder(
                "SELECT s.id, s.class_id AS classId, c.class_code AS classCode, c.class_name AS className, " +
                        " co.course_name AS courseName, s.classroom_id AS classroomId, r.room_name AS roomName, " +
                        " s.time_slot_id AS timeSlotId, ts.slot_code AS slotCode, ts.day_of_week AS dayOfWeek, " +
                        " ts.section_start AS sectionStart, ts.section_end AS sectionEnd, s.week_start AS weekStart, " +
                        " s.week_end AS weekEnd, s.week_pattern AS weekPattern, s.schedule_type AS scheduleType, " +
                        " mt.teacher_name AS teacherName " +
                        "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id " +
                        "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_classroom r ON r.id=s.classroom_id " +
                        "LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id LEFT JOIN base_teacher mt ON mt.id=c.main_teacher_id " +
                        "WHERE s.deleted=0 AND s.status=1 AND s.term_id=? ");
        if (studentId != null) {
            sql.append(" AND s.publish_status='PUBLISHED' ");
            sql.append(" AND EXISTS (SELECT 1 FROM enroll_selection e WHERE e.deleted=0 AND e.class_id=s.class_id " +
                    " AND e.student_id=? AND e.status='SELECTED') ");
            args.add(studentId);
        }
        if (teacherId != null) {
            sql.append(" AND (c.main_teacher_id=? OR EXISTS (SELECT 1 FROM teach_class_teacher t " +
                    "WHERE t.deleted=0 AND t.class_id=c.id AND t.teacher_id=?)) ");
            args.add(teacherId);
            args.add(teacherId);
        }
        sql.append(" ORDER BY ts.day_of_week, ts.section_start");
        List<Map<String, Object>> schedules = TeachingSupport.camel(jdbc.queryForList(sql.toString(), args.toArray()));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("term", TeachingSupport.camel(term));
        result.put("schedules", schedules);
        result.put("currentWeek", currentWeek(term));
        // 教学周列表供前端周次网格使用：第 N 周 = 学期开始日 + (N-1)*7 天，共 7 天。
        List<Map<String, Object>> weekList = new ArrayList<>();
        try {
            LocalDate start = TeachingSupport.toLocalDate(term.get("startDate"));
            int teachingWeeks = TeachingSupport.asInt(term.get("teachingWeeks"), 18);
            for (int i = 1; i <= teachingWeeks; i++) {
                LocalDate weekStart = start.plusDays((long) (i - 1) * 7);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("week", i);
                item.put("startDate", weekStart.toString());
                item.put("endDate", weekStart.plusDays(6).toString());
                weekList.add(item);
            }
        } catch (RuntimeException ignored) {
            // 学期开始日期缺失时返回空周列表，前端会回退为按周次数字渲染。
        }
        result.put("weeks", weekList);
        return result;
    }

    public List<Map<String, Object>> export(Long termId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT c.class_code AS classCode, c.class_name AS className, co.course_name AS courseName, " +
                        " mt.teacher_name AS teacherName, r.room_name AS roomName, ts.slot_code AS slotCode, " +
                        " s.week_start AS weekStart, s.week_end AS weekEnd, s.week_pattern AS weekPattern " +
                        "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id " +
                        "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_teacher mt ON mt.id=c.main_teacher_id " +
                        "LEFT JOIN base_classroom r ON r.id=s.classroom_id LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id " +
                        "WHERE s.deleted=0 AND s.status=1 AND s.term_id=? " +
                        "ORDER BY ts.day_of_week, ts.section_start", termId));
    }

    private int currentWeek(Map<String, Object> term) {
        try {
            LocalDate start = TeachingSupport.toLocalDate(term.get("startDate"));
            int week = TeachingSupport.weekOf(start, LocalDate.now());
            return Math.max(1, week);
        } catch (RuntimeException e) {
            return 1;
        }
    }

    private void validate(TeachingDtos.ScheduleSaveDTO dto, Long excludeScheduleId) {
        Long classCount = jdbc.queryForObject("SELECT COUNT(*) FROM teach_class WHERE deleted=0 AND status='OPEN' AND id=?",
                Long.class, dto.getClassId());
        if (classCount == null || classCount == 0) {
            throw new BizException(ErrorCode.TEACH_CLASS_NOT_FOUND);
        }
        Map<String, Object> room = jdbc.queryForMap(
                "SELECT capacity, room_type AS roomType FROM base_classroom WHERE id=? AND deleted=0 AND status=1",
                dto.getClassroomId());
        Integer capacity = TeachingSupport.asInt(room.get("capacity"), 0);
        Integer classCapacity = jdbc.queryForObject("SELECT capacity FROM teach_class WHERE id=?", Integer.class, dto.getClassId());
        if (classCapacity != null && capacity < classCapacity) {
            throw new BizException(ErrorCode.ROOM_CAPACITY);
        }
        int start = dto.getWeekStart() == null ? 1 : dto.getWeekStart();
        int end = dto.getWeekEnd() == null ? 18 : dto.getWeekEnd();
        if (start < 1 || end > 30 || end < start) {
            throw new BizException(ErrorCode.WEEK_RANGE);
        }
        Map<String, Object> conflict = conflictDetector.detect(new ScheduleConflictDetector.Candidate(
                dto.getClassId(), dto.getClassroomId(), dto.getTimeSlotId(), start, end,
                dto.getWeekPattern(), dto.getScheduleType(), excludeScheduleId));
        if (Boolean.TRUE.equals(conflict.get("conflict"))) {
            throw new BizException(ErrorCode.SCHEDULE_CONFLICT, String.valueOf(conflict.get("message")));
        }
        List<Long> mainTeachers = jdbc.queryForList(
                "SELECT main_teacher_id FROM teach_class WHERE id=? AND main_teacher_id IS NOT NULL", Long.class, dto.getClassId());
        Long mainTeacher = mainTeachers.isEmpty() ? null : mainTeachers.get(0);
        if (mainTeacher != null) {
            Map<String, Object> teacherConflict = conflictDetector.detectTeacherConflict(
                    mainTeacher, dto.getTimeSlotId(), start, end, dto.getWeekPattern(), dto.getClassId());
            if (Boolean.TRUE.equals(teacherConflict.get("conflict"))) {
                throw new BizException(ErrorCode.SCHEDULE_CONFLICT, String.valueOf(teacherConflict.get("message")));
            }
        }
    }
}