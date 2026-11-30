package com.fdzcxy.jwc.academic.enrollment.service;

import com.fdzcxy.jwc.academic.enrollment.dto.EnrollmentDtos;
import com.fdzcxy.jwc.academic.enrollment.support.EnrollmentSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 模块 4 核心服务：选课轮次、开放教学班、选课/退选、抽签、课表。
 *
 * <p>规则落地顺序见 docs/14 第 7.1 节：轮次 → 缴费 → 重复/已修 → 学分 → 必修优先 →
 * 先修 → 理论实验 → 时间冲突 → 类别替代 → Redis 预扣 → DB 唯一索引/乐观锁。</p>
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EnrollmentService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final EnrollmentSupport support;
    private final SelectionSeatService seatService;

    // ==================== 轮次 ====================

    public PageResult<Map<String, Object>> pageRounds(Long termId, String status, String mode,
                                                      String keyword, long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE r.deleted = 0 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append(" AND r.term_id = ? ");
            args.add(termId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND r.status = ? ");
            args.add(status);
        }
        if (mode != null && !mode.isBlank()) {
            where.append(" AND r.mode = ? ");
            args.add(mode);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (r.round_code LIKE ? OR r.round_name LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        String count = "SELECT COUNT(*) FROM enroll_round r " + where;
        String data = """
                SELECT r.id, r.term_id AS termId, t.term_code AS termName, r.round_code AS roundCode,
                       r.round_name AS roundName, r.round_type AS roundType, r.mode,
                       r.scope_desc AS scopeDesc, r.start_time AS startTime, r.end_time AS endTime,
                       r.lottery_time AS lotteryTime, r.withdraw_start_time AS withdrawStartTime,
                       r.withdraw_end_time AS withdrawEndTime, r.max_credits AS maxCredits,
                       r.min_credits AS minCredits, r.allow_withdraw AS allowWithdraw,
                       r.status, r.sort_no AS sortNo,
                       (SELECT COUNT(*) FROM enroll_round_class rc WHERE rc.round_id = r.id AND rc.deleted = 0) AS classCount,
                       (SELECT COALESCE(SUM(rc.capacity_limit), 0) FROM enroll_round_class rc
                          WHERE rc.round_id = r.id AND rc.deleted = 0) AS totalCapacity,
                       (SELECT COUNT(*) FROM enroll_selection es WHERE es.round_id = r.id
                          AND es.deleted = 0 AND es.status IN ('SUBMITTED','SELECTED','WAITLIST')) AS selectedCount
                FROM enroll_round r
                JOIN base_term t ON t.id = r.term_id
                """ + where + " ORDER BY r.sort_no, r.id DESC";
        return support.page(count, data, args, pageNum, pageSize);
    }

    public Map<String, Object> roundDetail(Long id) {
        Map<String, Object> round = requireRound(id);
        round.put("scopes", scopes(id));
        round.put("classes", roundClasses(id));
        return round;
    }

    @Transactional
    public Map<String, Object> createRound(EnrollmentDtos.RoundSaveDTO dto) {
        validateRound(dto);
        jdbc.update("""
                INSERT INTO enroll_round(term_id, round_code, round_name, round_type, mode, scope_desc,
                    start_time, end_time, lottery_time, withdraw_start_time, withdraw_end_time,
                    max_credits, min_credits, allow_withdraw, status, sort_no, create_by, update_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'DRAFT', ?, ?, ?)
                """, dto.getTermId(), dto.getRoundCode(), dto.getRoundName(), nvl(dto.getRoundType(), "ELECTIVE"),
                nvl(dto.getMode(), "FIRST_COME"), dto.getScopeDesc(),
                support.dateTime(dto.getStartTime()), support.dateTime(dto.getEndTime()),
                support.dateTime(dto.getLotteryTime()), support.dateTime(dto.getWithdrawStartTime()),
                support.dateTime(dto.getWithdrawEndTime()), dto.getMaxCredits(), dto.getMinCredits(),
                dto.getAllowWithdraw() == null || dto.getAllowWithdraw() ? 1 : 0,
                dto.getSortNo() == null ? 0 : dto.getSortNo(), support.loginUser().getUserId(),
                support.loginUser().getUserId());
        Long id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return roundDetail(id);
    }

    @Transactional
    public Map<String, Object> updateRound(Long id, EnrollmentDtos.RoundSaveDTO dto) {
        Map<String, Object> round = requireRound(id);
        if (!"DRAFT".equals(round.get("status"))) {
            throw new BizException(ErrorCode.ROUND_STATUS, "仅草稿轮次可修改");
        }
        validateRound(dto);
        jdbc.update("""
                UPDATE enroll_round SET term_id=?, round_code=?, round_name=?, round_type=?, mode=?,
                    scope_desc=?, start_time=?, end_time=?, lottery_time=?, withdraw_start_time=?,
                    withdraw_end_time=?, max_credits=?, min_credits=?, allow_withdraw=?, sort_no=?,
                    update_by=? WHERE id=? AND deleted=0
                """, dto.getTermId(), dto.getRoundCode(), dto.getRoundName(), nvl(dto.getRoundType(), "ELECTIVE"),
                nvl(dto.getMode(), "FIRST_COME"), dto.getScopeDesc(),
                support.dateTime(dto.getStartTime()), support.dateTime(dto.getEndTime()),
                support.dateTime(dto.getLotteryTime()), support.dateTime(dto.getWithdrawStartTime()),
                support.dateTime(dto.getWithdrawEndTime()), dto.getMaxCredits(), dto.getMinCredits(),
                dto.getAllowWithdraw() == null || dto.getAllowWithdraw() ? 1 : 0,
                dto.getSortNo() == null ? 0 : dto.getSortNo(), support.loginUser().getUserId(), id);
        return roundDetail(id);
    }

    @Transactional
    public void deleteRound(Long id) {
        Map<String, Object> round = requireRound(id);
        if (!"DRAFT".equals(round.get("status"))) {
            throw new BizException(ErrorCode.ROUND_STATUS, "仅草稿轮次可删除");
        }
        Long selected = jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_selection WHERE round_id=? AND deleted=0", Long.class, id);
        if (selected != null && selected > 0) {
            throw new BizException(ErrorCode.ROUND_STATUS, "轮次已有选课记录，不能删除");
        }
        jdbc.update("UPDATE enroll_round SET deleted=1 WHERE id=?", id);
    }

    @Transactional
    public Map<String, Object> publishRound(Long id) {
        Map<String, Object> round = requireRound(id);
        if (!"DRAFT".equals(round.get("status"))) {
            throw new BizException(ErrorCode.ROUND_STATUS, "仅草稿轮次可发布");
        }
        Long classCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_round_class WHERE round_id=? AND deleted=0", Long.class, id);
        if (classCount == null || classCount == 0) {
            throw new BizException(ErrorCode.ROUND_STATUS, "请先配置本轮开放教学班");
        }
        if (round.get("startTime") == null || round.get("endTime") == null) {
            throw new BizException(ErrorCode.ROUND_STATUS, "请配置选课开始与结束时间");
        }
        jdbc.update("UPDATE enroll_round SET status='PUBLISHED' WHERE id=? AND status='DRAFT'", id);
        return roundDetail(id);
    }

    @Transactional
    public Map<String, Object> closeRound(Long id) {
        requireRound(id);
        jdbc.update("UPDATE enroll_round SET status='CLOSED' WHERE id=?", id);
        return roundDetail(id);
    }

    public List<Map<String, Object>> scopes(Long roundId) {
        return jdbc.queryForList("""
                SELECT id, scope_type AS scopeType, ref_id AS refId, remark
                FROM enroll_round_scope WHERE round_id=? AND deleted=0 ORDER BY id
                """, roundId);
    }

    @Transactional
    public List<Map<String, Object>> saveScopes(Long roundId, List<EnrollmentDtos.RoundScopeDTO> list) {
        Map<String, Object> round = requireRound(roundId);
        if (!"DRAFT".equals(round.get("status"))) {
            throw new BizException(ErrorCode.ROUND_STATUS, "仅草稿轮次可修改适用范围");
        }
        jdbc.update("UPDATE enroll_round_scope SET deleted=1 WHERE round_id=? AND deleted=0", roundId);
        for (EnrollmentDtos.RoundScopeDTO dto : list) {
            jdbc.update("""
                    INSERT INTO enroll_round_scope(round_id, scope_type, ref_id, remark, create_by, update_by)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, roundId, dto.getScopeType(), dto.getRefId(), dto.getRemark(),
                    support.loginUser().getUserId(), support.loginUser().getUserId());
        }
        return scopes(roundId);
    }

    public List<Map<String, Object>> roundClasses(Long roundId) {
        return jdbc.queryForList("""
                SELECT rc.id, rc.class_id AS classId, c.class_code AS classCode, c.class_name AS className,
                       co.course_name AS courseName, co.credit, c.capacity, c.selected_count AS selectedCount,
                       COALESCE(rc.capacity_limit, c.capacity) AS capacityLimit,
                       COALESCE(rc.reserved_seats, 0) AS reservedSeats, rc.sort_no AS sortNo
                FROM enroll_round_class rc
                JOIN teach_class c ON c.id = rc.class_id AND c.deleted = 0
                JOIN base_course co ON co.id = c.course_id AND co.deleted = 0
                WHERE rc.round_id = ? AND rc.deleted = 0 ORDER BY rc.sort_no, rc.id
                """, roundId);
    }

    @Transactional
    public List<Map<String, Object>> saveRoundClasses(Long roundId, List<EnrollmentDtos.RoundClassDTO> list) {
        Map<String, Object> round = requireRound(roundId);
        if (!"DRAFT".equals(round.get("status"))) {
            throw new BizException(ErrorCode.ROUND_STATUS, "仅草稿轮次可修改开放教学班");
        }
        jdbc.update("UPDATE enroll_round_class SET deleted=1 WHERE round_id=? AND deleted=0", roundId);
        Long termId = support.longVal(round, "termId");
        for (EnrollmentDtos.RoundClassDTO dto : list) {
            Map<String, Object> c = jdbc.queryForMap("""
                    SELECT id, term_id AS termId, capacity, status FROM teach_class WHERE id=? AND deleted=0
                    """, dto.getClassId());
            if (!Objects.equals(support.longVal(c, "termId"), termId) || !"OPEN".equals(c.get("status"))) {
                throw new BizException(ErrorCode.BIZ_RULE, "教学班不属于本学期的开课班级");
            }
            int capacity = dto.getCapacityLimit() == null
                    ? support.intVal(c, "capacity", 0) : dto.getCapacityLimit();
            jdbc.update("""
                    INSERT INTO enroll_round_class(round_id, class_id, capacity_limit, reserved_seats, sort_no,
                        create_by, update_by) VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, roundId, dto.getClassId(), capacity,
                    dto.getReservedSeats() == null ? 0 : dto.getReservedSeats(),
                    dto.getSortNo() == null ? 0 : dto.getSortNo(),
                    support.loginUser().getUserId(), support.loginUser().getUserId());
        }
        return roundClasses(roundId);
    }

    public List<Map<String, Object>> activeRounds() {
        Map<String, Object> student = support.student();
        Long termId = support.currentTermId();
        List<Map<String, Object>> rounds = jdbc.queryForList("""
                SELECT r.id, r.round_code AS roundCode, r.round_name AS roundName, r.round_type AS roundType,
                       r.mode, r.start_time AS startTime, r.end_time AS endTime, r.lottery_time AS lotteryTime,
                       r.status, r.sort_no AS sortNo
                FROM enroll_round r
                WHERE r.term_id=? AND r.deleted=0
                  AND r.status IN ('PUBLISHED','RUNNING','LOTTERY')
                ORDER BY r.sort_no, r.id
                """, termId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> r : rounds) {
            if (applies(support.longVal(r, "id"), student)) {
                result.add(r);
            }
        }
        return result;
    }

    public Map<String, Object> statistics(Long roundId) {
        Map<String, Object> round = requireRound(roundId);
        Map<String, Object> result = new LinkedHashMap<>(round);
        result.put("classCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_round_class WHERE round_id=? AND deleted=0", Long.class, roundId));
        // 总容量 = 各开放教学班容量（优先取轮次容量上限，未设置则取教学班容量）之和
        result.put("totalCapacity", jdbc.queryForObject("""
                SELECT COALESCE(SUM(COALESCE(rc.capacity_limit, c.capacity)), 0)
                FROM enroll_round_class rc
                JOIN teach_class c ON c.id = rc.class_id
                WHERE rc.round_id = ? AND rc.deleted = 0
                """, Long.class, roundId));
        result.put("submitted", countSelection(roundId, "SUBMITTED"));
        result.put("selected", countSelection(roundId, "SELECTED"));
        result.put("waitlist", countSelection(roundId, "WAITLIST"));
        result.put("classes", jdbc.queryForList("""
                SELECT rc.class_id AS classId, c.class_code AS classCode, c.class_name AS className,
                       co.course_name AS courseName, COALESCE(rc.capacity_limit, c.capacity) AS capacityLimit,
                       COALESCE(rc.reserved_seats, 0) AS reservedSeats, c.selected_count AS selectedCount,
                       (SELECT COUNT(*) FROM enroll_selection es WHERE es.round_id=rc.round_id
                          AND es.class_id=rc.class_id AND es.status IN ('SUBMITTED','SELECTED','WAITLIST')
                          AND es.deleted=0) AS applyCount
                FROM enroll_round_class rc
                JOIN teach_class c ON c.id=rc.class_id
                JOIN base_course co ON co.id=c.course_id
                WHERE rc.round_id=? AND rc.deleted=0 ORDER BY applyCount DESC
                """, roundId));
        return result;
    }

    // ==================== 开放班 ====================

    public List<Map<String, Object>> offerings(Long roundId, String keyword, Long termId) {
        Map<String, Object> student = support.student();
        Map<String, Object> round;
        if (roundId == null) {
            List<Map<String, Object>> active = activeRounds();
            if (active.isEmpty()) {
                throw new BizException(ErrorCode.ROUND_WINDOW, "当前没有可参与的选课轮次");
            }
            round = requireRound(support.longVal(active.get(0), "id"));
        } else {
            round = requireRound(roundId);
        }
        if (!applies(support.longVal(round, "id"), student)) {
            throw new BizException(ErrorCode.SELECTION_SCOPE, "你不在本轮选课范围内");
        }
        StringBuilder where = new StringBuilder(" WHERE rc.round_id=? AND rc.deleted=0 AND c.deleted=0 ");
        List<Object> args = new ArrayList<>();
        args.add(round.get("id"));
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (c.class_code LIKE ? OR c.class_name LIKE ? OR co.course_name LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        String sql = """
                SELECT c.id AS classId, c.class_code AS classCode, c.class_name AS className,
                       c.course_id AS courseId, co.course_code AS courseCode, co.course_name AS courseName,
                       co.credit, co.assess_type AS assessType, c.capacity, c.selected_count AS selectedCount,
                       COALESCE(rc.capacity_limit, c.capacity) AS capacityLimit,
                       COALESCE(rc.reserved_seats, 0) AS reservedSeats,
                       GREATEST(LEAST(COALESCE(rc.capacity_limit, c.capacity), c.capacity)
                           - c.selected_count - COALESCE(rc.reserved_seats, 0), 0) AS available,
                       (SELECT GROUP_CONCAT(DISTINCT t.teacher_name SEPARATOR '、')
                          FROM teach_class_teacher tct JOIN base_teacher t ON t.id=tct.teacher_id
                          WHERE tct.class_id=c.id AND tct.deleted=0) AS teacherNames,
                       (SELECT GROUP_CONCAT(CONCAT(ts.slot_code, ' ', r2.room_name) SEPARATOR '；')
                          FROM teach_schedule s
                          JOIN base_time_slot ts ON ts.id=s.time_slot_id
                          LEFT JOIN base_classroom r2 ON r2.id=s.classroom_id
                          WHERE s.class_id=c.id AND s.status=1 AND s.publish_status='PUBLISHED' AND s.deleted=0) AS timeText,
                       (SELECT COUNT(*) FROM enroll_selection es2 WHERE es2.student_id=? AND es2.course_id=c.course_id
                          AND es2.term_id=c.term_id AND es2.status='SELECTED' AND es2.deleted=0) AS alreadySelected
                FROM enroll_round_class rc
                JOIN teach_class c ON c.id = rc.class_id
                JOIN base_course co ON co.id = c.course_id
                """ + where + " ORDER BY rc.sort_no, c.class_code";
        List<Object> allArgs = new ArrayList<>();
        allArgs.add(student.get("studentId"));
        allArgs.addAll(args);
        List<Map<String, Object>> rows = jdbc.queryForList(sql, allArgs.toArray());
        for (Map<String, Object> row : rows) {
            row.put("roundId", round.get("id"));
            row.put("roundName", round.get("roundName"));
        }
        return rows;
    }

    public Map<String, Object> offeringDetail(Long classId) {
        Map<String, Object> c = jdbc.queryForMap("""
                SELECT c.id AS classId, c.class_code AS classCode, c.class_name AS className,
                       c.course_id AS courseId, co.course_code AS courseCode, co.course_name AS courseName,
                       co.credit, co.assess_type AS assessType, co.score_mode AS scoreMode,
                       c.capacity, c.selected_count AS selectedCount, c.class_type AS classType,
                       c.campus, c.remark,
                       (SELECT GROUP_CONCAT(DISTINCT t.teacher_name SEPARATOR '、')
                          FROM teach_class_teacher tct JOIN base_teacher t ON t.id=tct.teacher_id
                          WHERE tct.class_id=c.id AND tct.deleted=0) AS teacherNames
                FROM teach_class c JOIN base_course co ON co.id=c.course_id
                WHERE c.id=? AND c.deleted=0
                """, classId);
        c.put("schedules", jdbc.queryForList("""
                SELECT s.id, s.week_start AS weekStart, s.week_end AS weekEnd, s.week_pattern AS weekPattern,
                       s.schedule_type AS scheduleType, ts.slot_code AS slotCode, ts.day_of_week AS dayOfWeek,
                       ts.section_start AS sectionStart, ts.section_end AS sectionEnd,
                       ts.start_time AS startTime, ts.end_time AS endTime,
                       r.room_name AS classroomName, b.building_name AS buildingName
                FROM teach_schedule s
                JOIN base_time_slot ts ON ts.id=s.time_slot_id
                LEFT JOIN base_classroom r ON r.id=s.classroom_id
                LEFT JOIN base_building b ON b.id=r.building_id
                WHERE s.class_id=? AND s.deleted=0 AND s.status=1
                ORDER BY ts.day_of_week, ts.section_start
                """, classId));
        return c;
    }

    // ==================== 选课校验 ====================

    public Map<String, Object> check(EnrollmentDtos.SelectionCheckDTO dto) {
        Map<String, Object> student = support.student();
        Map<String, Object> round = requireRound(dto.getRoundId());
        Map<String, Object> cls = requireClass(dto.getClassId());
        List<Map<String, String>> reasons = new ArrayList<>();
        String applyType = dto.getApplyType() == null ? "NORMAL" : dto.getApplyType();
        BigDecimal credit = support.decimal(cls.get("credit"));

        // 1. 轮次窗口与状态
        if (!List.of("PUBLISHED", "RUNNING", "LOTTERY").contains(String.valueOf(round.get("status")))) {
            reasons.add(reason("42260", "当前轮次不在开放状态"));
        } else {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime start = support.dateTime(round.get("startTime"));
            LocalDateTime end = support.dateTime(round.get("endTime"));
            if (start != null && now.isBefore(start)) {
                reasons.add(reason("42261", "选课尚未开始"));
            }
            if (end != null && now.isAfter(end)) {
                reasons.add(reason("42261", "选课已结束"));
            }
        }
        // 2. 范围
        if (!applies(dto.getRoundId(), student)) {
            reasons.add(reason("42272", "你不在本轮选课范围内"));
        }
        // 3. 教学班属于本轮且开放
        Long inRound = jdbc.queryForObject("""
                SELECT COUNT(*) FROM enroll_round_class WHERE round_id=? AND class_id=? AND deleted=0
                """, Long.class, dto.getRoundId(), dto.getClassId());
        if (inRound == null || inRound == 0) {
            reasons.add(reason("42272", "该教学班不在当前轮次开放范围"));
        }
        if (!"OPEN".equals(cls.get("status"))) {
            reasons.add(reason("42276", "教学班已关闭"));
        }
        // 4. 已修课程/重复选课
        Long passed = jdbc.queryForObject("""
                SELECT COUNT(*) FROM grade_record WHERE student_id=? AND course_id=?
                  AND is_pass=1 AND is_effective=1 AND deleted=0
                """, Long.class, student.get("studentId"), cls.get("courseId"));
        if (passed != null && passed > 0 && "NORMAL".equals(applyType)) {
            reasons.add(reason("42209", "该课程已取得学分，如需刷分请走刷分重修"));
        }
        Long sameCourse = jdbc.queryForObject("""
                SELECT COUNT(*) FROM enroll_selection WHERE student_id=? AND course_id=? AND term_id=?
                  AND status='SELECTED' AND deleted=0
                """, Long.class, student.get("studentId"), cls.get("courseId"), cls.get("termId"));
        if (sameCourse != null && sameCourse > 0) {
            reasons.add(reason("42209", "本学期已选中该课程的其他教学班"));
        }
        // 5. 缴费
        if (configBool("selection.payment.required", true)) {
            Long unpaid = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM fee_bill WHERE student_id=? AND term_id=? AND bill_type='TUITION'
                      AND status <> 'PAID' AND deleted=0
                    """, Long.class, student.get("studentId"), cls.get("termId"));
            if (unpaid != null && unpaid > 0) {
                reasons.add(reason("42267", "存在未缴学费，暂不能选课"));
            }
        }
        // 6. 学分上限
        if (!"SUBMITTED".equals(round.get("mode"))) {
            BigDecimal selectedCredits = support.decimal(jdbc.queryForObject("""
                    SELECT COALESCE(SUM(credits),0) FROM enroll_selection
                    WHERE student_id=? AND term_id=? AND status='SELECTED' AND deleted=0
                    """, Object.class, student.get("studentId"), cls.get("termId")));
            BigDecimal max = round.get("maxCredits") == null
                    ? configDecimal("selection.credits.max", new BigDecimal("30"))
                    : support.decimal(round.get("maxCredits"));
            if (selectedCredits.add(credit).compareTo(max) > 0) {
                reasons.add(reason("42262", "学期修读学分将超过上限 " + max.stripTrailingZeros().toPlainString()));
            }
        }
        // 7. 先修课程
        if (configBool("selection.prerequisite.enforce", true)) {
            List<Map<String, Object>> prereqs = jdbc.queryForList("""
                    SELECT p.pre_course_id AS preCourseId, p.min_score AS minScore, co.course_name AS courseName
                    FROM base_course_prerequisite p JOIN base_course co ON co.id=p.pre_course_id
                    WHERE p.course_id=? AND p.deleted=0
                    """, cls.get("courseId"));
            for (Map<String, Object> p : prereqs) {
                Long ok = jdbc.queryForObject("""
                        SELECT COUNT(*) FROM grade_record WHERE student_id=? AND course_id=?
                          AND is_effective=1 AND is_pass=1 AND total_score >= ? AND deleted=0
                        """, Long.class, student.get("studentId"), p.get("preCourseId"),
                        support.decimal(p.get("minScore")));
                if (ok == null || ok == 0) {
                    reasons.add(reason("42264", "未通过先修课程：" + p.get("courseName")));
                }
            }
        }
        // 8. 理论实验捆绑
        if (configBool("selection.theory_lab.bundle", true)) {
            List<Map<String, Object>> links = jdbc.queryForList("""
                    SELECT linked_course_id AS linkedCourseId, course_id AS courseId, co.course_name AS courseName
                    FROM base_course_link l JOIN base_course co ON co.id=CASE WHEN l.course_id=? THEN l.linked_course_id ELSE l.course_id END
                    WHERE l.link_type='THEORY_LAB' AND l.must_together=1 AND l.deleted=0
                      AND (l.course_id=? OR l.linked_course_id=?)
                    """, cls.get("courseId"), cls.get("courseId"), cls.get("courseId"));
            for (Map<String, Object> link : links) {
                Long otherSelected = jdbc.queryForObject("""
                        SELECT COUNT(*) FROM enroll_selection WHERE student_id=? AND term_id=? AND course_id=?
                          AND status IN ('SELECTED','SUBMITTED') AND deleted=0
                        """, Long.class, student.get("studentId"), cls.get("termId"), link.get("linkedCourseId"));
                Long otherPassed = jdbc.queryForObject("""
                        SELECT COUNT(*) FROM grade_record WHERE student_id=? AND course_id=? AND is_pass=1
                          AND is_effective=1 AND deleted=0
                        """, Long.class, student.get("studentId"), link.get("linkedCourseId"));
                if ((otherSelected == null || otherSelected == 0) && (otherPassed == null || otherPassed == 0)) {
                    reasons.add(reason("42273", "理论课与配套实验须同时选择，缺少：" + link.get("courseName")));
                }
            }
        }
        // 9. 时间冲突
        if (configBool("selection.schedule.conflict", true)) {
            Long conflicts = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM teach_schedule s1
                    JOIN teach_schedule s2 ON s2.time_slot_id=s1.time_slot_id AND s2.status=1 AND s2.deleted=0
                    JOIN enroll_selection es ON es.class_id=s2.class_id AND es.status='SELECTED' AND es.deleted=0
                    WHERE s1.class_id=? AND s1.status=1 AND s1.deleted=0 AND es.student_id=?
                      AND LEAST(s1.week_end,s2.week_end) >= GREATEST(s1.week_start,s2.week_start)
                    """, Long.class, dto.getClassId(), student.get("studentId"));
            if (conflicts != null && conflicts > 0) {
                reasons.add(reason("42265", "与已选课程上课时间冲突"));
            }
        }
        // 10. 余量
        Map<String, Object> rc = jdbc.queryForMap("""
                SELECT rc.capacity_limit AS capacityLimit, rc.reserved_seats AS reservedSeats,
                       c.selected_count AS selectedCount, c.capacity
                FROM enroll_round_class rc JOIN teach_class c ON c.id=rc.class_id
                WHERE rc.round_id=? AND rc.class_id=? AND rc.deleted=0
                """, dto.getRoundId(), dto.getClassId());
        int capacity = support.intVal(rc, "capacity", 0);
        int capacityLimit = rc.get("capacityLimit") == null ? capacity : support.intVal(rc, "capacityLimit", 0);
        int available = Math.max(0, Math.min(capacityLimit, capacity)
                - support.intVal(rc, "selectedCount", 0) - support.intVal(rc, "reservedSeats", 0));
        if (available <= 0 && !"LOTTERY".equals(round.get("mode"))) {
            reasons.add(reason("40901", "该教学班余量不足"));
        }
        BigDecimal before = support.decimal(jdbc.queryForObject("""
                SELECT COALESCE(SUM(credits),0) FROM enroll_selection
                WHERE student_id=? AND term_id=? AND status IN ('SELECTED','SUBMITTED') AND deleted=0
                """, Object.class, student.get("studentId"), cls.get("termId")));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pass", reasons.isEmpty());
        result.put("reasons", reasons);
        result.put("creditBefore", before);
        result.put("creditAfter", before.add(credit));
        result.put("available", available);
        result.put("roundId", dto.getRoundId());
        result.put("classId", dto.getClassId());
        return result;
    }

    // ==================== 选课 ====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> select(EnrollmentDtos.SelectionCreateDTO dto) {
        Map<String, Object> student = support.student();
        Map<String, Object> check = check(dto);
        if (!Boolean.TRUE.equals(check.get("pass"))) {
            @SuppressWarnings("unchecked")
            List<Map<String, String>> reasons = (List<Map<String, String>>) check.get("reasons");
            Map<String, String> first = reasons.get(0);
            throw new BizException(Integer.parseInt(first.get("code")), first.get("message"));
        }
        Map<String, Object> round = requireRound(dto.getRoundId());
        Map<String, Object> cls = requireClass(dto.getClassId());
        Long roundId = dto.getRoundId();
        Long classId = dto.getClassId();
        Long studentId = support.longVal(student, "studentId");
        if (!seatService.tryLock(roundId, classId, studentId)) {
            throw new BizException(ErrorCode.BIZ_RULE, "请勿重复提交");
        }
        boolean seatOccupied = false;
        try {
            // 抽签轮次只收集志愿，不占用座位；开奖时中签才增加 selected_count
            if (!"LOTTERY".equals(round.get("mode"))) {
                int available = support.intVal(check, "available", 0);
                SelectionSeatService.SeatResult seat = seatService.tryOccupy(
                        roundId, classId, available, configInt("selection.seat.redis.ttl_seconds", 300));
                if (!seat.success()) {
                    throw new BizException(40901, "该教学班余量不足");
                }
                seatOccupied = true;

                // 行锁住本轮容量配置，避免同一教学班并发超卖
                Map<String, Object> rc = jdbc.queryForMap("""
                        SELECT rc.capacity_limit AS capacityLimit, rc.reserved_seats AS reservedSeats,
                               c.capacity, c.selected_count AS selectedCount, c.version
                        FROM enroll_round_class rc JOIN teach_class c ON c.id=rc.class_id
                        WHERE rc.round_id=? AND rc.class_id=? AND rc.deleted=0 FOR UPDATE
                        """, roundId, classId);
                Long count = jdbc.queryForObject("""
                        SELECT COUNT(*) FROM enroll_selection WHERE round_id=? AND class_id=?
                          AND status IN ('SUBMITTED','SELECTED','WAITLIST') AND deleted=0
                        """, Long.class, roundId, classId);
                int capacity = support.intVal(rc, "capacity", 0);
                int capacityLimit = rc.get("capacityLimit") == null ? capacity : support.intVal(rc, "capacityLimit", 0);
                int limit = Math.min(capacityLimit, capacity) - support.intVal(rc, "reservedSeats", 0);
                if ((count == null ? 0 : count) >= limit) {
                    throw new BizException(40901, "该教学班余量不足");
                }
                int version = support.intVal(rc, "version", 0);
                int updated = jdbc.update("""
                        UPDATE teach_class SET selected_count=selected_count+1, version=version+1
                        WHERE id=? AND selected_count < capacity AND version=?
                        """, classId, version);
                if (updated == 0) {
                    throw new BizException(40901, "该教学班余量不足");
                }
            }
            String status = "LOTTERY".equals(round.get("mode")) ? "SUBMITTED" : "SELECTED";
            String applyType = dto.getApplyType() == null ? "NORMAL" : dto.getApplyType();
            jdbc.update("""
                    INSERT INTO enroll_selection(student_id, term_id, round_id, class_id, course_id, apply_type,
                        status, credits, choice_no, selected_time, fee_status, version, create_by, update_by, remark)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), ?, 0, ?, ?, ?)
                    """, studentId, cls.get("termId"), roundId, classId, cls.get("courseId"), applyType,
                    status, cls.get("credit"), dto.getChoiceNo() == null ? 1 : dto.getChoiceNo(),
                    "RETAKE".equals(applyType) ? "UNPAID" : "EXEMPT",
                    support.loginUser().getUserId(), support.loginUser().getUserId(), dto.getRemark());
            Long selectionId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
            seatOccupied = false;
            return selectionDetail(selectionId);
        } catch (DuplicateKeyException e) {
            throw new BizException(40902, "请勿重复选课");
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("选课失败 classId={} studentId={}", classId, studentId, e);
            throw new BizException(ErrorCode.INTERNAL_ERROR);
        } finally {
            if (seatOccupied) {
                seatService.release(roundId, classId);
            }
            seatService.unlock(roundId, classId, studentId);
        }
    }

    public PageResult<Map<String, Object>> mySelections(Long termId, String status, long pageNum, long pageSize) {
        Long studentId = support.studentId();
        Long term = termId == null ? support.currentTermId() : termId;
        StringBuilder where = new StringBuilder(" WHERE es.student_id=? AND es.term_id=? AND es.deleted=0 ");
        List<Object> args = new ArrayList<>();
        args.add(studentId);
        args.add(term);
        if (status != null && !status.isBlank()) {
            where.append(" AND es.status=? ");
            args.add(status);
        }
        String count = "SELECT COUNT(*) FROM enroll_selection es " + where;
        String data = """
                SELECT es.id, es.class_id AS classId, c.class_code AS classCode, c.class_name AS className,
                       co.course_name AS courseName, co.credit, es.apply_type AS applyType, es.status,
                       es.choice_no AS choiceNo, es.wait_no AS waitNo, es.selected_time AS selectedTime,
                       es.fee_status AS feeStatus, es.round_id AS roundId,
                       (SELECT GROUP_CONCAT(DISTINCT t.teacher_name SEPARATOR '、')
                          FROM teach_class_teacher tct JOIN base_teacher t ON t.id=tct.teacher_id
                          WHERE tct.class_id=es.class_id AND tct.deleted=0) AS teacherNames,
                       (SELECT GROUP_CONCAT(CONCAT(ts.slot_code, ' ', r.room_name) SEPARATOR '；')
                          FROM teach_schedule s JOIN base_time_slot ts ON ts.id=s.time_slot_id
                          LEFT JOIN base_classroom r ON r.id=s.classroom_id
                          WHERE s.class_id=es.class_id AND s.status=1 AND s.publish_status='PUBLISHED'
                            AND s.deleted=0) AS timeText,
                       CASE WHEN es.status='SELECTED' THEN 1 ELSE 0 END AS canWithdraw
                FROM enroll_selection es
                JOIN teach_class c ON c.id=es.class_id
                JOIN base_course co ON co.id=es.course_id
                """ + where + " ORDER BY es.id DESC";
        return support.page(count, data, args, pageNum, pageSize);
    }

    public Map<String, Object> selectionDetail(Long id) {
        Long studentId = support.studentId();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT es.id, es.student_id AS studentId, es.class_id AS classId, c.class_code AS classCode,
                       c.class_name AS className, es.course_id AS courseId, co.course_code AS courseCode,
                       co.course_name AS courseName, co.credit, es.apply_type AS applyType, es.status,
                       es.choice_no AS choiceNo, es.wait_no AS waitNo, es.selected_time AS selectedTime,
                       es.withdrawn_time AS withdrawnTime, es.fee_status AS feeStatus, es.round_id AS roundId
                FROM enroll_selection es
                JOIN teach_class c ON c.id=es.class_id JOIN base_course co ON co.id=es.course_id
                WHERE es.id=? AND es.deleted=0
                """, id);
        if (rows.isEmpty() || !Objects.equals(support.longVal(rows.get(0), "studentId"), studentId)) {
            throw new BizException(ErrorCode.SELECTION_NOT_FOUND);
        }
        return rows.get(0);
    }

    // ==================== 退选 ====================

    @Transactional
    public Map<String, Object> withdraw(Long selectionId, String reason) {
        Map<String, Object> sel = selectionDetail(selectionId);
        if (!"SELECTED".equals(sel.get("status"))) {
            throw new BizException(ErrorCode.SELECTION_STATUS, "当前选课状态不允许退选");
        }
        Map<String, Object> round = requireRound(support.longVal(sel, "roundId"));
        if (!Objects.equals(round.get("allowWithdraw"), 1)) {
            throw new BizException(ErrorCode.ROUND_STATUS, "本轮不允许退选");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime ws = support.dateTime(round.get("withdrawStartTime"));
        LocalDateTime we = support.dateTime(round.get("withdrawEndTime"));
        if (ws != null && now.isBefore(ws) || we != null && now.isAfter(we)) {
            throw new BizException(ErrorCode.SELECTION_WITHDRAW_EXPIRED, "不在退选申请时间内");
        }
        Long exists = jdbc.queryForObject("""
                SELECT COUNT(*) FROM enroll_withdraw_apply WHERE selection_id=? AND status='PENDING' AND deleted=0
                """, Long.class, selectionId);
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "该选课已有进行中的退选申请");
        }
        String applyNo = "W" + System.currentTimeMillis() + (100 + RANDOM.nextInt(900));
        jdbc.update("""
                INSERT INTO enroll_withdraw_apply(apply_no, selection_id, student_id, class_id, reason, status,
                    apply_time, create_by, update_by) VALUES (?, ?, ?, ?, ?, 'PENDING', NOW(), ?, ?)
                """, applyNo, selectionId, support.studentId(), sel.get("classId"), reason,
                support.loginUser().getUserId(), support.loginUser().getUserId());
        Long applyId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        if (!configBool("selection.withdraw.approval", true)) {
            auditWithdraw(applyId, true, "系统直接退选");
        }
        return jdbc.queryForMap("SELECT * FROM enroll_withdraw_apply WHERE id=?", applyId);
    }

    public PageResult<Map<String, Object>> withdrawApplies(Long termId, String status, long pageNum, long pageSize) {
        Long studentId = support.studentId();
        StringBuilder where = new StringBuilder(" WHERE w.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (!support.isAdmin()) {
            where.append(" AND w.student_id=? ");
            args.add(studentId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND w.status=? ");
            args.add(status);
        }
        if (termId != null) {
            where.append(" AND c.term_id=? ");
            args.add(termId);
        }
        String count = "SELECT COUNT(*) FROM enroll_withdraw_apply w JOIN teach_class c ON c.id=w.class_id " + where;
        String data = """
                SELECT w.id, w.apply_no AS applyNo, w.selection_id AS selectionId, w.student_id AS studentId,
                       s.student_no AS studentNo, s.student_name AS studentName, w.class_id AS classId,
                       co.course_name AS courseName, w.reason, w.status, w.apply_time AS applyTime,
                       w.finish_time AS finishTime
                FROM enroll_withdraw_apply w
                JOIN teach_class c ON c.id=w.class_id
                JOIN base_course co ON co.id=c.course_id
                JOIN base_student s ON s.id=w.student_id
                """ + where + " ORDER BY w.id DESC";
        return support.page(count, data, args, pageNum, pageSize);
    }

    @Transactional
    public Map<String, Object> auditWithdraw(Long applyId, boolean approved, String rejectReason) {
        Map<String, Object> apply = jdbc.queryForMap("""
                SELECT id, selection_id AS selectionId, class_id AS classId, status FROM enroll_withdraw_apply
                WHERE id=? AND deleted=0
                """, applyId);
        if (!"PENDING".equals(apply.get("status"))) {
            throw new BizException(ErrorCode.BIZ_RULE, "该退选申请已处理");
        }
        if (approved) {
            Map<String, Object> sel = jdbc.queryForMap("""
                    SELECT id, status, round_id AS roundId, class_id AS classId FROM enroll_selection
                    WHERE id=? AND deleted=0
                    """, apply.get("selectionId"));
            if ("SELECTED".equals(sel.get("status"))) {
                jdbc.update("""
                        UPDATE enroll_selection SET status='WITHDRAWN', withdrawn_time=NOW(), version=version+1,
                            update_by=? WHERE id=? AND status='SELECTED'
                        """, support.loginUser().getUserId(), apply.get("selectionId"));
                jdbc.update("""
                        UPDATE teach_class SET selected_count=GREATEST(selected_count-1,0), version=version+1
                        WHERE id=?
                        """, apply.get("classId"));
                seatService.release(support.longVal(sel, "roundId"), support.longVal(sel, "classId"));
            }
            jdbc.update("""
                    UPDATE enroll_withdraw_apply SET status='APPROVED', finish_time=NOW(), update_by=? WHERE id=?
                    """, support.loginUser().getUserId(), applyId);
        } else {
            jdbc.update("""
                    UPDATE enroll_withdraw_apply SET status='REJECTED', finish_time=NOW(), remark=?, update_by=?
                    WHERE id=?
                    """, rejectReason, support.loginUser().getUserId(), applyId);
        }
        return jdbc.queryForMap("SELECT * FROM enroll_withdraw_apply WHERE id=?", applyId);
    }

    // ==================== 抽签 ====================

    @Transactional
    public Map<String, Object> lottery(Long roundId) {
        Map<String, Object> round = requireRound(roundId);
        if (!"LOTTERY".equals(round.get("mode"))) {
            throw new BizException(ErrorCode.LOTTERY_STATUS, "该轮次不是抽签模式");
        }
        Long drawn = jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_lottery_result WHERE round_id=? AND deleted=0", Long.class, roundId);
        if (drawn != null && drawn > 0) {
            return lotteryStatistics(roundId);
        }
        List<Map<String, Object>> vols = jdbc.queryForList("""
                SELECT es.id AS selectionId, es.student_id AS studentId, es.class_id AS classId,
                       es.course_id AS courseId, es.choice_no AS choiceNo, es.priority_no AS priorityNo,
                       rc.capacity_limit AS capacityLimit, rc.reserved_seats AS reservedSeats,
                       c.selected_count AS selectedCount, c.capacity
                FROM enroll_selection es
                JOIN enroll_round_class rc ON rc.round_id=es.round_id AND rc.class_id=es.class_id
                JOIN teach_class c ON c.id=es.class_id
                WHERE es.round_id=? AND es.status='SUBMITTED' AND es.deleted=0
                """, roundId);
        for (Map<String, Object> v : vols) {
            v.put("randomNo", support.randomNo());
        }
        vols.sort(Comparator
                .comparing((Map<String, Object> v) -> support.intVal(v, "priorityNo", 0), Comparator.reverseOrder())
                .thenComparing(v -> support.intVal(v, "choiceNo", 1))
                .thenComparing(v -> support.decimal(v.get("randomNo"))));
        Map<Long, Integer> classSelected = new HashMap<>();
        String batchNo = "L" + System.currentTimeMillis();
        int win = 0, wait = 0, lose = 0;
        boolean waitlist = configBool("selection.lottery.waitlist_enabled", true);
        for (Map<String, Object> v : vols) {
            Long classId = support.longVal(v, "classId");
            Long courseId = support.longVal(v, "courseId");
            Long studentId = support.longVal(v, "studentId");
            Long already = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM enroll_selection WHERE student_id=? AND course_id=? AND term_id=?
                      AND status='SELECTED' AND deleted=0
                    """, Long.class, studentId, courseId, round.get("termId"));
            boolean hasCourse = already != null && already > 0;
            int used = classSelected.getOrDefault(classId, 0);
            int capacity = support.intVal(v, "capacity", 0);
            int capacityLimit = v.get("capacityLimit") == null ? capacity : support.intVal(v, "capacityLimit", 0);
            int limit = Math.min(capacityLimit, capacity) - support.intVal(v, "reservedSeats", 0);
            String result;
            if (hasCourse) {
                result = "LOSE";
                jdbc.update("UPDATE enroll_selection SET status='INVALID', update_by=? WHERE id=?",
                        support.loginUser().getUserId(), v.get("selectionId"));
                lose++;
            } else if (used < limit) {
                result = "WIN";
                classSelected.put(classId, used + 1);
                jdbc.update("""
                        UPDATE enroll_selection SET status='SELECTED', selected_time=NOW(), version=version+1,
                            update_by=? WHERE id=?
                        """, support.loginUser().getUserId(), v.get("selectionId"));
                jdbc.update("""
                        UPDATE teach_class SET selected_count=selected_count+1, version=version+1 WHERE id=?
                        """, classId);
                win++;
            } else if (waitlist) {
                result = "WAIT";
                Integer maxWait = jdbc.queryForObject("""
                        SELECT COALESCE(MAX(wait_no),0) FROM enroll_selection
                        WHERE round_id=? AND class_id=? AND status='WAITLIST' AND deleted=0
                        """, Integer.class, roundId, classId);
                jdbc.update("""
                        UPDATE enroll_selection SET status='WAITLIST', wait_no=?, update_by=? WHERE id=?
                        """, (maxWait == null ? 0 : maxWait) + 1, support.loginUser().getUserId(), v.get("selectionId"));
                wait++;
            } else {
                result = "LOSE";
                jdbc.update("UPDATE enroll_selection SET status='INVALID', update_by=? WHERE id=?",
                        support.loginUser().getUserId(), v.get("selectionId"));
                lose++;
            }
            jdbc.update("""
                    INSERT INTO enroll_lottery_result(round_id, class_id, student_id, selection_id, choice_no,
                        random_no, priority_score, result, draw_batch_no, draw_time, create_by, update_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), ?, ?)
                    """, roundId, classId, studentId, v.get("selectionId"), v.get("choiceNo"),
                    v.get("randomNo"), support.decimal(v.get("priorityNo")), result, batchNo,
                    support.loginUser().getUserId(), support.loginUser().getUserId());
        }
        jdbc.update("UPDATE enroll_round SET status='CLOSED' WHERE id=?", roundId);
        Map<String, Object> stat = lotteryStatistics(roundId);
        stat.put("batchNo", batchNo);
        stat.put("win", win);
        stat.put("wait", wait);
        stat.put("lose", lose);
        return stat;
    }

    public Map<String, Object> lotteryStatistics(Long roundId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("roundId", roundId);
        result.put("total", jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_lottery_result WHERE round_id=? AND deleted=0", Long.class, roundId));
        result.put("win", jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_lottery_result WHERE round_id=? AND result='WIN' AND deleted=0",
                Long.class, roundId));
        result.put("wait", jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_lottery_result WHERE round_id=? AND result='WAIT' AND deleted=0",
                Long.class, roundId));
        result.put("lose", jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_lottery_result WHERE round_id=? AND result='LOSE' AND deleted=0",
                Long.class, roundId));
        result.put("batchNo", jdbc.queryForList("SELECT DISTINCT draw_batch_no FROM enroll_lottery_result WHERE round_id=? LIMIT 1",
                String.class, roundId).stream().findFirst().orElse(null));
        return result;
    }

    public PageResult<Map<String, Object>> lotteryResults(Long roundId, Long classId, long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE r.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (!support.isAdmin()) {
            where.append(" AND r.student_id=? ");
            args.add(support.studentId());
        }
        if (roundId != null) {
            where.append(" AND r.round_id=? ");
            args.add(roundId);
        }
        if (classId != null) {
            where.append(" AND r.class_id=? ");
            args.add(classId);
        }
        String count = "SELECT COUNT(*) FROM enroll_lottery_result r " + where;
        String data = """
                SELECT r.id, r.round_id AS roundId, r.class_id AS classId, c.class_code AS classCode,
                       r.student_id AS studentId, s.student_no AS studentNo, s.student_name AS studentName,
                       r.choice_no AS choiceNo, r.random_no AS randomNo, r.priority_score AS priorityScore,
                       r.result, r.draw_batch_no AS batchNo, r.draw_time AS drawTime
                FROM enroll_lottery_result r
                JOIN teach_class c ON c.id=r.class_id
                JOIN base_student s ON s.id=r.student_id
                """ + where + " ORDER BY r.class_id, r.result, r.random_no";
        return support.page(count, data, args, pageNum, pageSize);
    }

    // ==================== 课表 ====================

    public Map<String, Object> timetable(Long termId, String type) {
        Long term = termId == null ? support.currentTermId() : termId;
        Long userId = support.loginUser().getUserId();
        Long studentId = support.studentId();
        List<Map<String, Object>> items = "TEACHER".equals(type) || isTeacher()
                ? jdbc.queryForList("""
                SELECT c.id AS classId, c.class_code AS classCode, c.class_name AS className,
                       co.course_name AS courseName, co.credit,
                       (SELECT GROUP_CONCAT(DISTINCT t.teacher_name SEPARATOR '、') FROM teach_class_teacher tct
                          JOIN base_teacher t ON t.id=tct.teacher_id WHERE tct.class_id=c.id AND tct.deleted=0) AS teacherNames,
                       ts.slot_code AS timeSlot, ts.day_of_week AS dayOfWeek, ts.section_start AS sectionStart,
                       ts.section_end AS sectionEnd, r.room_name AS classroom, s.week_start AS weekStart,
                       s.week_end AS weekEnd, s.week_pattern AS weekPattern
                FROM teach_class_teacher tct
                JOIN teach_class c ON c.id=tct.class_id
                JOIN base_course co ON co.id=c.course_id
                JOIN teach_schedule s ON s.class_id=c.id AND s.status=1 AND s.publish_status='PUBLISHED' AND s.deleted=0
                JOIN base_time_slot ts ON ts.id=s.time_slot_id
                LEFT JOIN base_classroom r ON r.id=s.classroom_id
                WHERE tct.teacher_id=(SELECT id FROM base_teacher WHERE user_id=? AND deleted=0 LIMIT 1)
                  AND c.term_id=? AND tct.deleted=0 AND c.deleted=0
                ORDER BY ts.day_of_week, ts.section_start
                """, userId, term)
                : jdbc.queryForList("""
                SELECT c.id AS classId, c.class_code AS classCode, c.class_name AS className,
                       co.course_name AS courseName, co.credit,
                       (SELECT GROUP_CONCAT(DISTINCT t.teacher_name SEPARATOR '、') FROM teach_class_teacher tct
                          JOIN base_teacher t ON t.id=tct.teacher_id WHERE tct.class_id=c.id AND tct.deleted=0) AS teacherNames,
                       ts.slot_code AS timeSlot, ts.day_of_week AS dayOfWeek, ts.section_start AS sectionStart,
                       ts.section_end AS sectionEnd, r.room_name AS classroom, s.week_start AS weekStart,
                       s.week_end AS weekEnd, s.week_pattern AS weekPattern
                FROM enroll_selection es
                JOIN teach_class c ON c.id=es.class_id
                JOIN base_course co ON co.id=c.course_id
                JOIN teach_schedule s ON s.class_id=c.id AND s.status=1 AND s.publish_status='PUBLISHED' AND s.deleted=0
                JOIN base_time_slot ts ON ts.id=s.time_slot_id
                LEFT JOIN base_classroom r ON r.id=s.classroom_id
                WHERE es.student_id=? AND es.term_id=? AND es.status='SELECTED' AND es.deleted=0
                ORDER BY ts.day_of_week, ts.section_start
                """, studentId, term);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("termId", term);
        result.put("items", items);
        return result;
    }

    public Map<String, Object> weekTimetable(Long termId, int weekNo) {
        Map<String, Object> all = timetable(termId, null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) all.get("items");
        List<Map<String, Object>> filtered = items.stream().filter(i -> {
            int start = support.intVal(i, "weekStart", 1);
            int end = support.intVal(i, "weekEnd", 18);
            if (weekNo < start || weekNo > end) {
                return false;
            }
            String pattern = String.valueOf(i.get("weekPattern"));
            if ("ODD".equals(pattern)) {
                return weekNo % 2 == 1;
            }
            if ("EVEN".equals(pattern)) {
                return weekNo % 2 == 0;
            }
            if ("ALL".equals(pattern) || pattern == null || pattern.isBlank() || "null".equals(pattern)) {
                return true;
            }
            for (String part : pattern.split(",")) {
                String[] range = part.trim().split("-");
                try {
                    int a = Integer.parseInt(range[0]);
                    int b = range.length > 1 ? Integer.parseInt(range[1]) : a;
                    if (weekNo >= a && weekNo <= b) {
                        return true;
                    }
                } catch (RuntimeException ignored) {
                    // 非标准周次表达式按不匹配处理，避免课表误显示
                }
            }
            return false;
        }).toList();
        all.put("weekNo", weekNo);
        all.put("items", filtered);
        return all;
    }

    public Map<String, Object> majorTimetable(Long majorId, Integer gradeYear, Long termId) {
        Long term = termId == null ? support.currentTermId() : termId;
        List<Map<String, Object>> items = jdbc.queryForList("""
                SELECT c.id AS classId, c.class_code AS classCode, c.class_name AS className,
                       co.course_name AS courseName, ts.slot_code AS timeSlot, r.room_name AS classroom,
                       (SELECT GROUP_CONCAT(DISTINCT t.teacher_name SEPARATOR '、') FROM teach_class_teacher tct
                          JOIN base_teacher t ON t.id=tct.teacher_id WHERE tct.class_id=c.id AND tct.deleted=0) AS teacherNames
                FROM teach_class c
                JOIN base_course co ON co.id=c.course_id
                LEFT JOIN teach_schedule s ON s.class_id=c.id AND s.status=1 AND s.publish_status='PUBLISHED' AND s.deleted=0
                LEFT JOIN base_time_slot ts ON ts.id=s.time_slot_id
                LEFT JOIN base_classroom r ON r.id=s.classroom_id
                WHERE c.term_id=? AND c.deleted=0 AND c.status='OPEN'
                  AND EXISTS (SELECT 1 FROM teach_class_scope sc WHERE sc.class_id=c.id AND sc.scope_type='MAJOR'
                                AND sc.ref_id=? AND sc.deleted=0)
                ORDER BY co.course_name
                """, term, majorId);
        return Map.of("termId", term, "majorId", majorId, "gradeYear", gradeYear, "items", items);
    }

    // ==================== 内部工具 ====================

    private Map<String, Object> requireRound(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, term_id AS termId, round_code AS roundCode, round_name AS roundName,
                       round_type AS roundType, mode, scope_desc AS scopeDesc, start_time AS startTime,
                       end_time AS endTime, lottery_time AS lotteryTime,
                       withdraw_start_time AS withdrawStartTime, withdraw_end_time AS withdrawEndTime,
                       max_credits AS maxCredits, min_credits AS minCredits, allow_withdraw AS allowWithdraw,
                       status, sort_no AS sortNo
                FROM enroll_round WHERE id=? AND deleted=0
                """, id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.ROUND_NOT_FOUND);
        }
        return rows.get(0);
    }

    private Map<String, Object> requireClass(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT c.id, c.class_code AS classCode, c.class_name AS className, c.course_id AS courseId,
                       c.term_id AS termId, c.credit, c.capacity, c.selected_count AS selectedCount,
                       c.status, co.course_name AS courseName, co.credit AS courseCredit
                FROM teach_class c JOIN base_course co ON co.id=c.course_id
                WHERE c.id=? AND c.deleted=0
                """, id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.TEACH_CLASS_NOT_FOUND);
        }
        return rows.get(0);
    }

    /** 轮次范围：无范围=全校；有范围时按年级/专业/方向/班级/学生逐一匹配。 */
    private boolean applies(Long roundId, Map<String, Object> student) {
        List<Map<String, Object>> scopes = jdbc.queryForList("""
                SELECT scope_type AS scopeType, ref_id AS refId FROM enroll_round_scope
                WHERE round_id=? AND deleted=0
                """, roundId);
        if (scopes.isEmpty()) {
            return true;
        }
        for (Map<String, Object> s : scopes) {
            Object ref = s.get("refId");
            String type = String.valueOf(s.get("scopeType"));
            switch (type) {
                case "GRADE" -> {
                    // 轮次范围存的是 base_grade.id，学生档案存的是入学年级（如 2022），
                    // 因此这里先按 id 反查年级再做比较，不能直接拿 id 与年级比较。
                    Long refGradeYear = jdbc.queryForObject(
                            "SELECT grade_year FROM base_grade WHERE id=? AND deleted=0", Long.class, ref);
                    if (refGradeYear != null
                            && Objects.equals(String.valueOf(student.get("gradeYear")), String.valueOf(refGradeYear))) {
                        return true;
                    }
                }
                case "MAJOR" -> {
                    if (Objects.equals(String.valueOf(student.get("majorId")), String.valueOf(ref))) {
                        return true;
                    }
                }
                case "DIRECTION" -> {
                    if (Objects.equals(String.valueOf(student.get("directionId")), String.valueOf(ref))) {
                        return true;
                    }
                }
                case "CLASS" -> {
                    if (Objects.equals(String.valueOf(student.get("classId")), String.valueOf(ref))) {
                        return true;
                    }
                }
                case "STUDENT" -> {
                    if (Objects.equals(String.valueOf(student.get("studentId")), String.valueOf(ref))
                            || Objects.equals(String.valueOf(student.get("id")), String.valueOf(ref))) {
                        return true;
                    }
                }
                default -> {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isTeacher() {
        List<String> roles = support.loginUser().getRoles();
        return roles != null && roles.stream().anyMatch(r -> "TEACHER".equals(r) || "教师".equals(r));
    }

    private Long countSelection(Long roundId, String status) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM enroll_selection WHERE round_id=? AND status=? AND deleted=0
                """, Long.class, roundId, status);
    }

    private Map<String, String> reason(String code, String message) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("message", message);
        return m;
    }

    private String nvl(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private void validateRound(EnrollmentDtos.RoundSaveDTO dto) {
        if (dto.getTermId() == null) {
            throw new BizException(40001, "学期不能为空");
        }
        LocalDateTime start = support.dateTime(dto.getStartTime());
        LocalDateTime end = support.dateTime(dto.getEndTime());
        if (start != null && end != null && !start.isBefore(end)) {
            throw new BizException(ErrorCode.BIZ_RULE, "选课开始时间必须早于结束时间");
        }
        if (dto.getMaxCredits() != null && dto.getMaxCredits().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "学分上限必须大于 0");
        }
    }

    public String config(String key, String defaultValue) {
        List<String> values = jdbc.queryForList("""
                SELECT config_value FROM sys_rule_config WHERE config_key=? AND status=1 AND deleted=0
                ORDER BY effective_term_id DESC, id DESC LIMIT 1
                """, String.class, key);
        return values.isEmpty() ? defaultValue : values.get(0);
    }

    public boolean configBool(String key, boolean defaultValue) {
        String v = config(key, String.valueOf(defaultValue));
        return "true".equalsIgnoreCase(v) || "1".equals(v);
    }

    public int configInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(config(key, String.valueOf(defaultValue)));
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }

    public BigDecimal configDecimal(String key, BigDecimal defaultValue) {
        try {
            return new BigDecimal(config(key, defaultValue.toPlainString()));
        } catch (RuntimeException e) {
            return defaultValue;
        }
    }
}