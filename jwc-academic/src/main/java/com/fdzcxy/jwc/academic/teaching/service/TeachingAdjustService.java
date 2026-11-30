package com.fdzcxy.jwc.academic.teaching.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.entity.TeachAdjustApply;
import com.fdzcxy.jwc.academic.teaching.entity.TeachSchedule;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachAdjustApplyMapper;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachScheduleMapper;
import com.fdzcxy.jwc.academic.teaching.support.TeachingSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 调课/停课服务。
 *
 * <p>申请时保存 old_snapshot，审批通过后按申请类型改 teach_schedule；
 * 时间/教室变更会重新做冲突检测，停课只把排课置为无效。修改后的排课回到 DRAFT，
 * 需要重新发布才对学生可见。</p>
 */
@Service
public class TeachingAdjustService {

    private final JdbcTemplate jdbc;
    private final TeachAdjustApplyMapper applyMapper;
    private final TeachScheduleMapper scheduleMapper;
    private final ScheduleConflictDetector conflictDetector;
    private final ObjectMapper objectMapper;

    public TeachingAdjustService(JdbcTemplate jdbc, TeachAdjustApplyMapper applyMapper,
                                 TeachScheduleMapper scheduleMapper, ScheduleConflictDetector conflictDetector,
                                 ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.applyMapper = applyMapper;
        this.scheduleMapper = scheduleMapper;
        this.conflictDetector = conflictDetector;
        this.objectMapper = objectMapper;
    }

    public PageResult<Map<String, Object>> page(Long termId, Long classId, String status, Long applicantId,
                                                long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE a.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append(" AND c.term_id=? ");
            args.add(termId);
        }
        if (classId != null) {
            where.append(" AND a.class_id=? ");
            args.add(classId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND a.status=? ");
            args.add(status);
        }
        if (applicantId != null) {
            where.append(" AND a.applicant_id=? ");
            args.add(applicantId);
        }
        String from = " FROM teach_adjust_apply a LEFT JOIN teach_class c ON c.id=a.class_id " +
                " LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_teacher t ON t.id=a.applicant_id " + where;
        String countSql = "SELECT COUNT(*) " + from;
        String dataSql = "SELECT a.id, a.apply_no AS applyNo, a.class_id AS classId, c.class_code AS classCode, " +
                " c.class_name AS className, co.course_name AS courseName, a.schedule_id AS scheduleId, " +
                " a.adjust_type AS adjustType, a.reason, a.status, a.applicant_id AS applicantId, " +
                " t.teacher_name AS applicantName, a.apply_time AS applyTime, a.finish_time AS finishTime " +
                from + " ORDER BY a.id DESC";
        return TeachingSupport.page(jdbc, countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT a.*, c.class_code AS classCode, c.class_name AS className, co.course_name AS courseName " +
                        "FROM teach_adjust_apply a LEFT JOIN teach_class c ON c.id=a.class_id " +
                        "LEFT JOIN base_course co ON co.id=c.course_id WHERE a.id=? AND a.deleted=0", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.ADJUST_APPLY_NOT_FOUND);
        }
        Map<String, Object> result = TeachingSupport.camel(rows.get(0));
        result.remove("deleted");
        return result;
    }

    @Transactional
    public Long apply(TeachingDtos.AdjustApplyDTO dto) {
        TeachSchedule schedule = scheduleMapper.selectById(dto.getScheduleId());
        if (schedule == null || Integer.valueOf(1).equals(schedule.getDeleted())) {
            throw new BizException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        Long pending = jdbc.queryForObject(
                "SELECT COUNT(*) FROM teach_adjust_apply WHERE deleted=0 AND schedule_id=? AND status='PENDING'",
                Long.class, dto.getScheduleId());
        if (pending != null && pending > 0) {
            throw new BizException(ErrorCode.ADJUST_DUPLICATE);
        }
        if (!List.of("CHANGE_TIME", "CHANGE_ROOM", "CHANGE_TEACHER", "SUSPEND").contains(dto.getAdjustType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法调课类型");
        }
        if ("CHANGE_TIME".equals(dto.getAdjustType()) && dto.getNewTimeSlotId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "换时间必须选择新时间片");
        }
        if ("CHANGE_ROOM".equals(dto.getAdjustType()) && dto.getNewClassroomId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "换教室必须选择新教室");
        }
        if ("CHANGE_TEACHER".equals(dto.getAdjustType()) && dto.getNewTeacherId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "换教师必须选择新教师");
        }
        TeachAdjustApply apply = new TeachAdjustApply();
        apply.setApplyNo("ADJ" + System.currentTimeMillis());
        apply.setClassId(schedule.getClassId());
        apply.setScheduleId(schedule.getId());
        apply.setAdjustType(dto.getAdjustType());
        apply.setReason(dto.getReason());
        apply.setOldSnapshot(snapshot(schedule));
        apply.setNewClassroomId(dto.getNewClassroomId());
        apply.setNewTimeSlotId(dto.getNewTimeSlotId());
        apply.setNewWeekStart(dto.getNewWeekStart());
        apply.setNewWeekEnd(dto.getNewWeekEnd());
        apply.setNewWeekPattern(dto.getNewWeekPattern());
        apply.setNewTeacherId(dto.getNewTeacherId());
        apply.setStatus("PENDING");
        apply.setApplicantId(SecurityUtils.getUserId());
        apply.setApplyTime(LocalDateTime.now());
        applyMapper.insert(apply);
        return apply.getId();
    }

    @Transactional
    public void approve(Long id, String comment) {
        TeachAdjustApply apply = requirePending(id);
        TeachSchedule schedule = scheduleMapper.selectById(apply.getScheduleId());
        if (schedule == null) {
            throw new BizException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        if ("SUSPEND".equals(apply.getAdjustType())) {
            schedule.setStatus(0);
        } else {
            if ("CHANGE_TIME".equals(apply.getAdjustType())) {
                schedule.setTimeSlotId(apply.getNewTimeSlotId());
                if (apply.getNewWeekStart() != null) {
                    schedule.setWeekStart(apply.getNewWeekStart());
                }
                if (apply.getNewWeekEnd() != null) {
                    schedule.setWeekEnd(apply.getNewWeekEnd());
                }
                if (apply.getNewWeekPattern() != null) {
                    schedule.setWeekPattern(apply.getNewWeekPattern());
                }
            }
            if ("CHANGE_ROOM".equals(apply.getAdjustType())) {
                schedule.setClassroomId(apply.getNewClassroomId());
            }
            if ("CHANGE_TEACHER".equals(apply.getAdjustType())) {
                jdbc.update("UPDATE teach_class SET main_teacher_id=?, update_time=NOW() WHERE id=?",
                        apply.getNewTeacherId(), schedule.getClassId());
                Long relation = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM teach_class_teacher WHERE deleted=0 AND class_id=? AND teacher_role='MAIN'",
                        Long.class, schedule.getClassId());
                if (relation == null || relation == 0) {
                    jdbc.update("INSERT INTO teach_class_teacher(class_id,teacher_id,teacher_role,teach_hours,create_time,update_time,deleted) " +
                                    "VALUES(?,?, 'MAIN', 0, NOW(), NOW(), 0)",
                            schedule.getClassId(), apply.getNewTeacherId());
                } else {
                    jdbc.update("UPDATE teach_class_teacher SET teacher_id=?, update_time=NOW() " +
                                    "WHERE deleted=0 AND class_id=? AND teacher_role='MAIN'",
                            apply.getNewTeacherId(), schedule.getClassId());
                }
            }
            Map<String, Object> conflict = conflictDetector.detect(new ScheduleConflictDetector.Candidate(
                    schedule.getClassId(), schedule.getClassroomId(), schedule.getTimeSlotId(),
                    schedule.getWeekStart(), schedule.getWeekEnd(), schedule.getWeekPattern(),
                    schedule.getScheduleType(), schedule.getId()));
            if (Boolean.TRUE.equals(conflict.get("conflict"))) {
                throw new BizException(ErrorCode.SCHEDULE_CONFLICT, String.valueOf(conflict.get("message")));
            }
            schedule.setPublishStatus("DRAFT");
            schedule.setPublishTime(null);
            schedule.setAdjustApplyId(apply.getId());
        }
        scheduleMapper.updateById(schedule);
        apply.setStatus("APPROVED");
        apply.setFinishTime(LocalDateTime.now());
        apply.setRemark(comment);
        applyMapper.updateById(apply);
    }

    @Transactional
    public void reject(Long id, String comment) {
        TeachAdjustApply apply = requirePending(id);
        apply.setStatus("REJECTED");
        apply.setFinishTime(LocalDateTime.now());
        apply.setRemark(comment);
        applyMapper.updateById(apply);
    }

    @Transactional
    public void withdraw(Long id) {
        TeachAdjustApply apply = applyMapper.selectById(id);
        if (apply == null || Integer.valueOf(1).equals(apply.getDeleted())) {
            throw new BizException(ErrorCode.ADJUST_APPLY_NOT_FOUND);
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw new BizException(ErrorCode.ADJUST_STATUS);
        }
        apply.setStatus("WITHDRAWN");
        apply.setFinishTime(LocalDateTime.now());
        applyMapper.updateById(apply);
    }

    private TeachAdjustApply requirePending(Long id) {
        TeachAdjustApply apply = applyMapper.selectById(id);
        if (apply == null || Integer.valueOf(1).equals(apply.getDeleted())) {
            throw new BizException(ErrorCode.ADJUST_APPLY_NOT_FOUND);
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw new BizException(ErrorCode.ADJUST_STATUS);
        }
        return apply;
    }

    private String snapshot(TeachSchedule schedule) {
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "classroomId", schedule.getClassroomId() == null ? 0 : schedule.getClassroomId(),
                    "timeSlotId", schedule.getTimeSlotId() == null ? 0 : schedule.getTimeSlotId(),
                    "weekStart", schedule.getWeekStart() == null ? 1 : schedule.getWeekStart(),
                    "weekEnd", schedule.getWeekEnd() == null ? 18 : schedule.getWeekEnd(),
                    "weekPattern", schedule.getWeekPattern() == null ? "ALL" : schedule.getWeekPattern()));
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }
}