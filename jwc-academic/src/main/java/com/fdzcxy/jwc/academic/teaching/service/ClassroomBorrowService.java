package com.fdzcxy.jwc.academic.teaching.service;

import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.entity.TeachClassroomBorrow;
import com.fdzcxy.jwc.academic.teaching.entity.TeachClassroomBorrowItem;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachClassroomBorrowItemMapper;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachClassroomBorrowMapper;
import com.fdzcxy.jwc.academic.teaching.support.TeachingSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 教室借用服务：申请主单 + 时间段明细，审批，冲突检测与使用日历。
 */
@Service
public class ClassroomBorrowService {

    private final JdbcTemplate jdbc;
    private final TeachClassroomBorrowMapper borrowMapper;
    private final TeachClassroomBorrowItemMapper itemMapper;

    public ClassroomBorrowService(JdbcTemplate jdbc, TeachClassroomBorrowMapper borrowMapper,
                                  TeachClassroomBorrowItemMapper itemMapper) {
        this.jdbc = jdbc;
        this.borrowMapper = borrowMapper;
        this.itemMapper = itemMapper;
    }

    public PageResult<Map<String, Object>> page(Long deptId, String status, Long applicantId, String keyword,
                                                long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE b.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (deptId != null) {
            where.append(" AND b.dept_id=? ");
            args.add(deptId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND b.status=? ");
            args.add(status);
        }
        if (applicantId != null) {
            where.append(" AND b.applicant_id=? ");
            args.add(applicantId);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (b.apply_no LIKE ? OR b.purpose LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        String from = " FROM teach_classroom_borrow b LEFT JOIN sys_dept d ON d.id=b.dept_id " +
                " LEFT JOIN base_teacher t ON t.id=b.applicant_id " + where;
        String countSql = "SELECT COUNT(*) " + from;
        String dataSql = "SELECT b.id, b.apply_no AS applyNo, b.applicant_id AS applicantId, " +
                " t.teacher_name AS applicantName, b.dept_id AS deptId, d.dept_name AS deptName, b.purpose, " +
                " b.expected_people AS expectedPeople, b.contact_phone AS contactPhone, b.status, " +
                " b.apply_time AS applyTime, b.finish_time AS finishTime " + from + " ORDER BY b.id DESC";
        PageResult<Map<String, Object>> result = TeachingSupport.page(jdbc, countSql, dataSql, args, pageNum, pageSize);
        // 列表页直接带出借用时间段，避免前端为每行再发一次详情请求。
        for (Map<String, Object> row : result.getRecords()) {
            Long id = TeachingSupport.asLong(row.get("id"));
            row.put("items", id == null ? List.of() : items(id));
        }
        return result;
    }

    public Map<String, Object> detail(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT b.*, d.dept_name AS deptName, t.teacher_name AS applicantName " +
                        "FROM teach_classroom_borrow b LEFT JOIN sys_dept d ON d.id=b.dept_id " +
                        "LEFT JOIN base_teacher t ON t.id=b.applicant_id WHERE b.id=? AND b.deleted=0", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.CLASSROOM_BORROW_NOT_FOUND);
        }
        Map<String, Object> result = TeachingSupport.camel(rows.get(0));
        result.remove("deleted");
        result.put("items", items(id));
        return result;
    }

    public List<Map<String, Object>> items(Long borrowId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT i.id, i.classroom_id AS classroomId, r.room_name AS roomName, r.room_name AS classroomName, i.borrow_date AS borrowDate, " +
                        " i.start_section AS startSection, i.end_section AS endSection, i.start_time AS startTime, " +
                        " i.end_time AS endTime, i.remark " +
                        "FROM teach_classroom_borrow_item i LEFT JOIN base_classroom r ON r.id=i.classroom_id " +
                        "WHERE i.deleted=0 AND i.borrow_id=? ORDER BY i.borrow_date, i.start_section", borrowId));
    }

    @Transactional
    public Long apply(TeachingDtos.BorrowSaveDTO dto) {
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "至少选择一个借用时间段");
        }
        TeachClassroomBorrow borrow = new TeachClassroomBorrow();
        borrow.setApplyNo("BRW" + System.currentTimeMillis());
        borrow.setApplicantId(SecurityUtils.getUserId());
        Long deptId = jdbc.queryForList(
                "SELECT dept_id FROM base_teacher WHERE user_id=?", Long.class, SecurityUtils.getUserId()).stream().findFirst().orElse(null);
        borrow.setDeptId(deptId);
        borrow.setPurpose(dto.getPurpose());
        borrow.setExpectedPeople(dto.getExpectedPeople());
        borrow.setContactPhone(dto.getContactPhone());
        borrow.setStatus("PENDING");
        borrow.setApplyTime(LocalDateTime.now());
        borrow.setRemark(dto.getRemark());
        borrowMapper.insert(borrow);
        for (TeachingDtos.BorrowItemDTO item : dto.getItems()) {
            validateItem(item);
            Map<String, Object> conflict = itemConflict(item, null);
            if (Boolean.TRUE.equals(conflict.get("conflict"))) {
                throw new BizException(ErrorCode.BORROW_CONFLICT, String.valueOf(conflict.get("message")));
            }
            TeachClassroomBorrowItem entity = new TeachClassroomBorrowItem();
            entity.setBorrowId(borrow.getId());
            entity.setClassroomId(item.getClassroomId());
            entity.setBorrowDate(item.getBorrowDate());
            entity.setStartSection(item.getStartSection());
            entity.setEndSection(item.getEndSection());
            entity.setRemark(item.getRemark());
            fillTime(entity, item);
            itemMapper.insert(entity);
        }
        return borrow.getId();
    }

    @Transactional
    public void withdraw(Long id) {
        TeachClassroomBorrow borrow = require(id);
        if (!"PENDING".equals(borrow.getStatus())) {
            throw new BizException(ErrorCode.ADJUST_STATUS);
        }
        borrow.setStatus("WITHDRAWN");
        borrow.setFinishTime(LocalDateTime.now());
        borrowMapper.updateById(borrow);
    }

    @Transactional
    public void approve(Long id, String comment) {
        TeachClassroomBorrow borrow = require(id);
        if (!"PENDING".equals(borrow.getStatus())) {
            throw new BizException(ErrorCode.ADJUST_STATUS);
        }
        for (Map<String, Object> item : jdbc.queryForList(
                "SELECT classroom_id AS classroomId, borrow_date AS borrowDate, start_section AS startSection, " +
                        " end_section AS endSection FROM teach_classroom_borrow_item WHERE deleted=0 AND borrow_id=?", id)) {
            TeachingDtos.BorrowItemDTO dto = new TeachingDtos.BorrowItemDTO();
            dto.setClassroomId(TeachingSupport.asLong(item.get("classroomId")));
            dto.setBorrowDate(TeachingSupport.toLocalDate(item.get("borrowDate")));
            dto.setStartSection(TeachingSupport.asInt(item.get("startSection"), 1));
            dto.setEndSection(TeachingSupport.asInt(item.get("endSection"), 2));
            Map<String, Object> conflict = itemConflict(dto, id);
            if (Boolean.TRUE.equals(conflict.get("conflict"))) {
                throw new BizException(ErrorCode.BORROW_CONFLICT, String.valueOf(conflict.get("message")));
            }
        }
        borrow.setStatus("APPROVED");
        borrow.setFinishTime(LocalDateTime.now());
        borrow.setRemark(comment);
        borrowMapper.updateById(borrow);
    }

    @Transactional
    public void reject(Long id, String comment) {
        TeachClassroomBorrow borrow = require(id);
        if (!"PENDING".equals(borrow.getStatus())) {
            throw new BizException(ErrorCode.ADJUST_STATUS);
        }
        borrow.setStatus("REJECTED");
        borrow.setFinishTime(LocalDateTime.now());
        borrow.setRemark(comment);
        borrowMapper.updateById(borrow);
    }

    public Map<String, Object> conflicts(TeachingDtos.BorrowConflictDTO dto) {
        List<Map<String, Object>> conflicts = new ArrayList<>();
        for (TeachingDtos.BorrowItemDTO item : dto.getItems()) {
            Map<String, Object> result = itemConflict(item, null);
            if (Boolean.TRUE.equals(result.get("conflict"))) {
                conflicts.add(result);
            }
        }
        return Map.of("conflict", !conflicts.isEmpty(), "conflicts", conflicts);
    }

    /**
     * 某日期区间的教室占用情况：教学排课 + 已批准借用。
     */
    public List<Map<String, Object>> usage(LocalDate from, LocalDate to, Long classroomId) {
        List<Map<String, Object>> result = new ArrayList<>();
        LocalDate start = from == null ? LocalDate.now() : from;
        LocalDate end = to == null ? start.plusDays(7) : to;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            List<Map<String, Object>> schedules = jdbc.queryForList(
                    "SELECT 'SCHEDULE' AS source, s.id, s.classroom_id AS classroomId, r.room_name AS roomName, " +
                            " ts.section_start AS startSection, ts.section_end AS endSection, co.course_name AS title, " +
                            " c.class_code AS remark " +
                            "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id " +
                            "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_classroom r ON r.id=s.classroom_id " +
                            "LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id " +
                            "WHERE s.deleted=0 AND s.status=1 AND ts.day_of_week=? AND (? IS NULL OR s.classroom_id=?)",
                    d.getDayOfWeek().getValue(), classroomId, classroomId);
            for (Map<String, Object> row : schedules) {
                Map<String, Object> item = TeachingSupport.camel(row);
                item.put("date", d.toString());
                result.add(item);
            }
            List<Map<String, Object>> borrows = jdbc.queryForList(
                    "SELECT 'BORROW' AS source, i.id, i.classroom_id AS classroomId, r.room_name AS roomName, " +
                            " i.start_section AS startSection, i.end_section AS endSection, b.purpose AS title, " +
                            " b.apply_no AS remark " +
                            "FROM teach_classroom_borrow_item i JOIN teach_classroom_borrow b ON b.id=i.borrow_id " +
                            "LEFT JOIN base_classroom r ON r.id=i.classroom_id " +
                            "WHERE i.deleted=0 AND b.deleted=0 AND b.status='APPROVED' AND i.borrow_date=? " +
                            " AND (? IS NULL OR i.classroom_id=?)",
                    d, classroomId, classroomId);
            for (Map<String, Object> row : borrows) {
                Map<String, Object> item = TeachingSupport.camel(row);
                item.put("date", d.toString());
                result.add(item);
            }
        }
        return result;
    }

    public List<Map<String, Object>> available(LocalDate date, Integer startSection, Integer endSection, Integer people) {
        if (date == null || startSection == null || endSection == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "日期和节次不能为空");
        }
        int start = Math.min(startSection, endSection);
        int end = Math.max(startSection, endSection);
        List<Map<String, Object>> rooms = jdbc.queryForList(
                "SELECT id, room_name AS roomName, building_id AS buildingId, capacity, room_type AS roomType " +
                        "FROM base_classroom WHERE deleted=0 AND status=1 ORDER BY room_name");
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> room : rooms) {
            if (people != null && people > TeachingSupport.asInt(room.get("capacity"), 0)) {
                continue;
            }
            List<Map<String, Object>> schedules = jdbc.queryForList(
                    "SELECT 1 FROM teach_schedule s JOIN base_time_slot ts ON ts.id=s.time_slot_id " +
                            "WHERE s.deleted=0 AND s.status=1 AND s.classroom_id=? AND ts.day_of_week=? " +
                            "AND ts.section_start<=? AND ts.section_end>=?",
                    room.get("id"), date.getDayOfWeek().getValue(), end, start);
            List<Map<String, Object>> borrows = jdbc.queryForList(
                    "SELECT 1 FROM teach_classroom_borrow_item i JOIN teach_classroom_borrow b ON b.id=i.borrow_id " +
                            "WHERE i.deleted=0 AND b.deleted=0 AND b.status IN ('PENDING','APPROVED') " +
                            "AND i.classroom_id=? AND i.borrow_date=? AND i.start_section<=? AND i.end_section>=?",
                    room.get("id"), date, end, start);
            if (schedules.isEmpty() && borrows.isEmpty()) {
                result.add(TeachingSupport.camel(room));
            }
        }
        return result;
    }

    private Map<String, Object> itemConflict(TeachingDtos.BorrowItemDTO item, Long excludeBorrowId) {
        validateItem(item);
        int start = Math.min(item.getStartSection(), item.getEndSection());
        int end = Math.max(item.getStartSection(), item.getEndSection());
        List<Map<String, Object>> schedules = jdbc.queryForList(
                "SELECT c.class_code AS classCode, co.course_name AS courseName, ts.slot_code AS slotCode " +
                        "FROM teach_schedule s JOIN teach_class c ON c.id=s.class_id " +
                        "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id " +
                        "WHERE s.deleted=0 AND s.status=1 AND s.classroom_id=? AND ts.day_of_week=? " +
                        "AND ts.section_start<=? AND ts.section_end>=?",
                item.getClassroomId(), item.getBorrowDate().getDayOfWeek().getValue(), end, start);
        if (!schedules.isEmpty()) {
            return Map.of("conflict", true, "message", "该教室在所选时间已有教学排课",
                    "conflicts", TeachingSupport.camel(schedules));
        }
        List<Map<String, Object>> borrows = jdbc.queryForList(
                "SELECT b.apply_no AS applyNo, i.start_section AS startSection, i.end_section AS endSection " +
                        "FROM teach_classroom_borrow_item i JOIN teach_classroom_borrow b ON b.id=i.borrow_id " +
                        "WHERE i.deleted=0 AND b.deleted=0 AND b.status IN ('PENDING','APPROVED') " +
                        "AND i.classroom_id=? AND i.borrow_date=? AND i.start_section<=? AND i.end_section>=? " +
                        "AND (? IS NULL OR b.id<>?)",
                item.getClassroomId(), item.getBorrowDate(), end, start, excludeBorrowId, excludeBorrowId);
        if (!borrows.isEmpty()) {
            return Map.of("conflict", true, "message", "该教室在所选时间已有借用申请",
                    "conflicts", TeachingSupport.camel(borrows));
        }
        return Map.of("conflict", false);
    }

    private void validateItem(TeachingDtos.BorrowItemDTO item) {
        if (item.getBorrowDate() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "借用日期不能为空");
        }
        int start = Math.min(item.getStartSection(), item.getEndSection());
        int end = Math.max(item.getStartSection(), item.getEndSection());
        if (start < 1 || end > 12) {
            throw new BizException(ErrorCode.BAD_REQUEST, "借用节次必须在 1-12 之间");
        }
        Long term = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_term WHERE deleted=0 AND start_date<=? AND end_date>=?",
                Long.class, item.getBorrowDate(), item.getBorrowDate());
        if (term == null || term == 0) {
            throw new BizException(ErrorCode.BORROW_DATE);
        }
        Long room = jdbc.queryForObject("SELECT COUNT(*) FROM base_classroom WHERE deleted=0 AND status=1 AND id=?",
                Long.class, item.getClassroomId());
        if (room == null || room == 0) {
            throw new BizException(ErrorCode.ROOM_TYPE, "教室不存在或已停用");
        }
    }

    private void fillTime(TeachClassroomBorrowItem entity, TeachingDtos.BorrowItemDTO item) {
        List<Map<String, Object>> slots = jdbc.queryForList(
                "SELECT start_time AS startTime, end_time AS endTime FROM base_time_slot " +
                        "WHERE deleted=0 AND day_of_week=? AND section_start>=? AND section_end<=? " +
                        "ORDER BY section_start LIMIT 1",
                item.getBorrowDate().getDayOfWeek().getValue(),
                Math.min(item.getStartSection(), item.getEndSection()),
                Math.max(item.getStartSection(), item.getEndSection()));
        if (!slots.isEmpty()) {
            entity.setStartTime(toLocalTime(slots.get(0).get("startTime")));
            entity.setEndTime(toLocalTime(slots.get(0).get("endTime")));
        }
    }

    /** JDBC 对 TIME 列可能返回 java.sql.Time，统一转 LocalTime。 */
    private java.time.LocalTime toLocalTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof java.time.LocalTime) {
            return (java.time.LocalTime) value;
        }
        if (value instanceof java.sql.Time) {
            return ((java.sql.Time) value).toLocalTime();
        }
        return java.time.LocalTime.parse(value.toString());
    }

    private TeachClassroomBorrow require(Long id) {
        TeachClassroomBorrow borrow = borrowMapper.selectById(id);
        if (borrow == null || Integer.valueOf(1).equals(borrow.getDeleted())) {
            throw new BizException(ErrorCode.CLASSROOM_BORROW_NOT_FOUND);
        }
        return borrow;
    }
}