package com.fdzcxy.jwc.academic.teaching.service;

import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.support.TeachingSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 排课冲突检测器。
 *
 * <p>时间冲突的思路：先把候选安排解析为 1..30 的周次位图，再与同时间片的已有安排比较
 * 周次位图是否有交集；教室冲突再交换教室维度。使用位图后单次比较是 O(周数) ≈ O(30)，
 * 比比较字符串区间稳定，也便于自动排课前向检查。</p>
 */
@Service
public class ScheduleConflictDetector {

    private final JdbcTemplate jdbc;

    public ScheduleConflictDetector(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Candidate(Long classId, Long classroomId, Long timeSlotId, int weekStart, int weekEnd,
                            String weekPattern, String scheduleType, Long excludeScheduleId) {
    }

    public Map<String, Object> detect(Candidate candidate) {
        return detect(candidate, termOfClass(candidate.classId()));
    }

    public Map<String, Object> detect(Candidate candidate, Long termId) {
        int start = candidate.weekStart() <= 0 ? 1 : candidate.weekStart();
        int end = candidate.weekEnd() <= 0 ? 18 : candidate.weekEnd();
        boolean[] candidateWeeks = TeachingSupport.weeks(candidate.weekPattern(), start, end);
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> conflicts = new ArrayList<>();
        result.put("conflict", false);
        result.put("conflicts", conflicts);
        if (candidate.timeSlotId() == null) {
            result.put("message", "请选择时间片");
            result.put("conflict", true);
            return result;
        }
        if (end < start) {
            result.put("message", "周次范围不合法");
            result.put("conflict", true);
            return result;
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.id, s.class_id AS classId, s.classroom_id AS classroomId, s.time_slot_id AS timeSlotId, " +
                        " s.week_start AS weekStart, s.week_end AS weekEnd, s.week_pattern AS weekPattern, " +
                        " s.schedule_type AS scheduleType, c.class_code AS classCode, c.class_name AS className, " +
                        " co.course_name AS courseName, r.room_name AS roomName " +
                        "FROM teach_schedule s LEFT JOIN teach_class c ON c.id=s.class_id " +
                        " LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_classroom r ON r.id=s.classroom_id " +
                        "WHERE s.deleted=0 AND s.status=1 AND s.term_id=? " +
                        " AND (s.time_slot_id=? OR s.classroom_id=?) " +
                        " AND (? IS NULL OR s.id<>?)",
                termId, candidate.timeSlotId(), candidate.classroomId(), candidate.excludeScheduleId(), candidate.excludeScheduleId());
        for (Map<String, Object> row : rows) {
            boolean[] weeks = TeachingSupport.weeks(
                    TeachingSupport.asString(row.get("weekPattern")),
                    TeachingSupport.asInt(row.get("weekStart"), 1),
                    TeachingSupport.asInt(row.get("weekEnd"), 18));
            if (!TeachingSupport.overlap(candidateWeeks, weeks)) {
                continue;
            }
            Map<String, Object> conflict = TeachingSupport.camel(row);
            boolean sameClass = candidate.classId() != null
                    && candidate.classId().equals(TeachingSupport.asLong(row.get("classId")));
            boolean sameRoom = candidate.classroomId() != null
                    && candidate.classroomId().equals(TeachingSupport.asLong(row.get("classroomId")));
            String type = sameClass ? "CLASS_TIME" : (sameRoom ? "ROOM_TIME" : "TEACHER_TIME");
            conflict.put("conflictType", type);
            conflict.put("message", "CLASS_TIME".equals(type)
                    ? "本教学班在该时间片已有安排"
                    : ("ROOM_TIME".equals(type) ? "教室在该时间片已被占用" : "教师在该时间片已有其他课程"));
            conflicts.add(conflict);
        }
        if (!conflicts.isEmpty()) {
            result.put("conflict", true);
            result.put("message", "检测到 " + conflicts.size() + " 处冲突");
        }
        return result;
    }

    public Map<String, Object> detect(TeachingDtos.ConflictQueryDTO dto) {
        return detect(new Candidate(dto.getClassId(), dto.getClassroomId(), dto.getTimeSlotId(),
                dto.getWeekStart() == null ? 1 : dto.getWeekStart(),
                dto.getWeekEnd() == null ? 18 : dto.getWeekEnd(),
                dto.getWeekPattern(), dto.getScheduleType(), dto.getExcludeScheduleId()),
                dto.getTermId() != null ? dto.getTermId() : termOfClass(dto.getClassId()));
    }

    /**
     * 教师冲突：同一教师在同一时间片已有其他教学班。
     * 教师与教学班的关联在主表 main_teacher_id 和 teach_class_teacher 中，两处都查。
     */
    public Map<String, Object> detectTeacherConflict(Long teacherId, Long timeSlotId, int weekStart, int weekEnd,
                                                     String weekPattern, Long excludeClassId) {
        Map<String, Object> result = new LinkedHashMap<>();
        boolean[] candidateWeeks = TeachingSupport.weeks(weekPattern, weekStart, weekEnd);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.id, s.class_id AS classId, s.time_slot_id AS timeSlotId, s.week_start AS weekStart, " +
                        " s.week_end AS weekEnd, s.week_pattern AS weekPattern, c.class_code AS classCode " +
                        "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id " +
                        "WHERE s.deleted=0 AND s.status=1 AND s.time_slot_id=? " +
                        " AND (? IS NULL OR s.class_id<>?) " +
                        " AND (c.main_teacher_id=? OR EXISTS (SELECT 1 FROM teach_class_teacher t " +
                        " WHERE t.deleted=0 AND t.class_id=c.id AND t.teacher_id=?))",
                timeSlotId, excludeClassId, excludeClassId, teacherId, teacherId);
        for (Map<String, Object> row : rows) {
            boolean[] weeks = TeachingSupport.weeks(TeachingSupport.asString(row.get("weekPattern")),
                    TeachingSupport.asInt(row.get("weekStart"), 1), TeachingSupport.asInt(row.get("weekEnd"), 18));
            if (TeachingSupport.overlap(candidateWeeks, weeks)) {
                result.put("conflict", true);
                result.put("message", "教师在该时间片已有课程");
                result.put("conflictClass", TeachingSupport.camel(row));
                return result;
            }
        }
        result.put("conflict", false);
        return result;
    }

    public Long termOfClass(Long classId) {
        if (classId == null) {
            return null;
        }
        List<Long> ids = jdbc.queryForList("SELECT term_id FROM teach_class WHERE id=? AND deleted=0", Long.class, classId);
        return ids.isEmpty() ? null : ids.get(0);
    }
}