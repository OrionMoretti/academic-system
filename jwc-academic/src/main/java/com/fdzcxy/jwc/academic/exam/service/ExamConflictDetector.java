package com.fdzcxy.jwc.academic.exam.service;

import com.fdzcxy.jwc.academic.exam.dto.ExamDtos;
import com.fdzcxy.jwc.academic.exam.support.ExamSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 考试四维冲突检测：学生、教室、监考教师、教师授课。
 *
 * <p>时间冲突判定：两个时间段严格重叠，即 candidate.start &lt; other.end 且 other.start &lt; candidate.end。
 * 考试时间粒度为分钟，因此同一天不同时间段的考试不会误判。</p>
 */
@Component
@RequiredArgsConstructor
public class ExamConflictDetector {

    private final JdbcTemplate jdbc;
    private final ExamSupport support;

    /** 返回四类冲突明细；conflict=true 表示至少存在一类冲突。 */
    public Map<String, Object> detect(ExamDtos.ConflictQueryDTO q) {
        LocalDate date = support.date(q.getExamDate());
        if (!support.time(q.getStartTime()).isBefore(support.time(q.getEndTime()))) {
            throw new BizException(ErrorCode.EXAM_TIME_INVALID, "结束时间必须晚于开始时间");
        }
        long exclude = q.getExamId() == null ? -1L : q.getExamId();
        List<Map<String, Object>> student = new ArrayList<>();
        List<Map<String, Object>> room = new ArrayList<>();
        List<Map<String, Object>> invigilator = new ArrayList<>();
        List<Map<String, Object>> teaching = new ArrayList<>();

        if (q.getClassId() != null) {
            student = jdbc.queryForList(
                    "SELECT DISTINCT e.id examId,e.exam_no examNo,e.exam_name examName,e.exam_date examDate,"
                            + "DATE_FORMAT(e.start_time,'%H:%i') startTime,DATE_FORMAT(e.end_time,'%H:%i') endTime "
                            + "FROM exam_arrangement e JOIN exam_student es ON es.exam_id=e.id AND es.deleted=0 "
                            + "WHERE e.deleted=0 AND e.status IN ('PUBLISHED','FINISHED') AND e.id<>? AND e.exam_date=? "
                            + "AND e.start_time<? AND ?<e.end_time "
                            + "AND es.student_id IN (SELECT student_id FROM enroll_selection WHERE deleted=0 "
                            + "AND class_id=? AND status='SELECTED')",
                    exclude, date, support.time(q.getEndTime()), support.time(q.getStartTime()), q.getClassId());
        }

        List<Long> roomIds = q.getClassroomIds() == null ? List.of() : q.getClassroomIds();
        if (!roomIds.isEmpty()) {
            String in = String.join(",", roomIds.stream().map(x -> "?").toList());
            List<Object> args = new ArrayList<>();
            args.add(exclude);
            args.add(date);
            args.add(support.time(q.getEndTime()));
            args.add(support.time(q.getStartTime()));
            args.addAll(roomIds);
            room = jdbc.queryForList(
                    "SELECT DISTINCT e.id examId,e.exam_no examNo,e.exam_name examName,e.exam_date examDate,"
                            + "DATE_FORMAT(e.start_time,'%H:%i') startTime,DATE_FORMAT(e.end_time,'%H:%i') endTime,"
                            + "er.classroom_id classroomId,cr.room_no roomNo "
                            + "FROM exam_arrangement e JOIN exam_room er ON er.exam_id=e.id AND er.deleted=0 "
                            + "LEFT JOIN base_classroom cr ON cr.id=er.classroom_id "
                            + "WHERE e.deleted=0 AND e.status IN ('PUBLISHED','FINISHED') AND e.id<>? AND e.exam_date=? "
                            + "AND e.start_time<? AND ?<e.end_time AND er.classroom_id IN (" + in + ")",
                    args.toArray());
        }

        List<Long> teacherIds = q.getInvigilatorIds() == null ? List.of() : q.getInvigilatorIds();
        if (!teacherIds.isEmpty()) {
            String in = String.join(",", teacherIds.stream().map(x -> "?").toList());
            List<Object> args = new ArrayList<>();
            args.add(exclude);
            args.add(date);
            args.add(support.time(q.getEndTime()));
            args.add(support.time(q.getStartTime()));
            args.addAll(teacherIds);
            invigilator = jdbc.queryForList(
                    "SELECT DISTINCT e.id examId,e.exam_no examNo,e.exam_name examName,e.exam_date examDate,"
                            + "DATE_FORMAT(e.start_time,'%H:%i') startTime,DATE_FORMAT(e.end_time,'%H:%i') endTime,"
                            + "ei.teacher_id teacherId,t.teacher_name teacherName "
                            + "FROM exam_arrangement e JOIN exam_invigilator ei ON ei.exam_id=e.id AND ei.deleted=0 "
                            + "LEFT JOIN base_teacher t ON t.id=ei.teacher_id "
                            + "WHERE e.deleted=0 AND e.status IN ('PUBLISHED','FINISHED') AND e.id<>? AND e.exam_date=? "
                            + "AND e.start_time<? AND ?<e.end_time AND ei.teacher_id IN (" + in + ")",
                    args.toArray());

            for (Long teacherId : teacherIds) {
                teaching.addAll(detectTeachingConflict(teacherId, date, support.time(q.getStartTime()),
                        support.time(q.getEndTime()), exclude));
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("conflict", !student.isEmpty() || !room.isEmpty() || !invigilator.isEmpty() || !teaching.isEmpty());
        result.put("studentConflicts", student);
        result.put("roomConflicts", room);
        result.put("invigilatorConflicts", invigilator);
        result.put("teachingConflicts", teaching);
        return result;
    }

    /** 教师授课冲突：按考试日期换算出教学周，再比对时间片。 */
    private List<Map<String, Object>> detectTeachingConflict(Long teacherId, LocalDate date,
                                                             java.time.LocalTime start, java.time.LocalTime end,
                                                             long excludeExamId) {
        Map<String, Object> term = support.first(
                "SELECT id,start_date FROM base_term WHERE deleted=0 AND id=?", support.currentTermId());
        if (term == null || term.get("start_date") == null) {
            return List.of();
        }
        LocalDate termStart = support.date(term.get("start_date"));
        long dayIndex = ChronoUnit.DAYS.between(termStart, date);
        int weekNo = (int) (dayIndex / 7) + 1;
        if (weekNo < 1) {
            return List.of();
        }
        int dayOfWeek = date.getDayOfWeek().getValue();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT DISTINCT c.id classId,c.class_code classCode,c.class_name className,"
                        + "co.course_name courseName,s.week_start weekStart,s.week_end weekEnd,s.week_pattern weekPattern,"
                        + "DATE_FORMAT(ts.start_time,'%H:%i') startTime,DATE_FORMAT(ts.end_time,'%H:%i') endTime "
                        + "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id AND c.deleted=0 "
                        + "JOIN base_course co ON co.id=c.course_id "
                        + "JOIN base_time_slot ts ON ts.id=s.time_slot_id "
                        + "WHERE s.deleted=0 AND s.status=1 AND ts.day_of_week=? "
                        + "AND (c.main_teacher_id=? OR EXISTS(SELECT 1 FROM teach_class_teacher tct "
                        + "WHERE tct.deleted=0 AND tct.class_id=c.id AND tct.teacher_id=?))",
                dayOfWeek, teacherId, teacherId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            int ws = support.asInt(row.get("weekStart"), 1);
            int we = support.asInt(row.get("weekEnd"), 18);
            if (weekNo < ws || weekNo > we) {
                continue;
            }
            if (!weekContains(support.str(row.get("weekPattern")), weekNo)) {
                continue;
            }
            java.time.LocalTime s = support.time(support.str(row.get("startTime")));
            java.time.LocalTime e = support.time(support.str(row.get("endTime")));
            if (start.isBefore(e) && s.isBefore(end)) {
                result.add(row);
            }
        }
        return result;
    }

    /** 周次模式匹配：ALL/ODD/EVEN 或 1-8,10-16 形式。 */
    private boolean weekContains(String pattern, int week) {
        if (pattern == null || pattern.isBlank() || "ALL".equalsIgnoreCase(pattern)) {
            return true;
        }
        if ("ODD".equalsIgnoreCase(pattern)) {
            return week % 2 == 1;
        }
        if ("EVEN".equalsIgnoreCase(pattern)) {
            return week % 2 == 0;
        }
        for (String part : pattern.split(",")) {
            String p = part.trim();
            if (p.isEmpty()) {
                continue;
            }
            if (p.contains("-")) {
                String[] range = p.split("-");
                try {
                    int a = Integer.parseInt(range[0].trim());
                    int b = Integer.parseInt(range[1].trim());
                    if (week >= a && week <= b) {
                        return true;
                    }
                } catch (Exception ignored) {
                    // 非法周次模式按不匹配处理，避免误判
                }
            } else if (String.valueOf(week).equals(p)) {
                return true;
            }
        }
        return false;
    }
}