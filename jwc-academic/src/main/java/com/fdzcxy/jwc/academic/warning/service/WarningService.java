package com.fdzcxy.jwc.academic.warning.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.student.support.StudentSupport;
import com.fdzcxy.jwc.academic.warning.dto.WarningDtos;
import com.fdzcxy.jwc.academic.warning.entity.WarnBatch;
import com.fdzcxy.jwc.academic.warning.entity.WarnHandle;
import com.fdzcxy.jwc.academic.warning.entity.WarnNotice;
import com.fdzcxy.jwc.academic.warning.entity.WarnRecord;
import com.fdzcxy.jwc.academic.warning.mapper.WarnBatchMapper;
import com.fdzcxy.jwc.academic.warning.mapper.WarnHandleMapper;
import com.fdzcxy.jwc.academic.warning.mapper.WarnNoticeMapper;
import com.fdzcxy.jwc.academic.warning.mapper.WarnRecordMapper;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageQuery;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 学业预警服务。
 *
 * <p>核心口径：
 * <ul>
 *   <li>学期成绩警告：有效成绩按学分加权 GPA &lt; 阈值（默认 1.5），严格小于；</li>
 *   <li>学年学业危机：该学年不及格学分 &gt; 修读总学分 × 阈值（默认 0.5），严格大于；</li>
 *   <li>两学年累计危机：前两学年累计不及格学分 &gt;= 修读总学分 × 阈值（默认 0.25），大于等于。</li>
 * </ul>
 * 所有阈值来自 sys_rule_config，不写死；同一学期同一类型只允许一个成功批次。</p>
 */
@Service
public class WarningService {

    private static final Set<String> BATCH_TYPES = Set.of("SEMESTER", "YEAR", "TWO_YEAR");
    private static final Set<String> NOTICE_CHANNELS = Set.of("PORTAL", "PRINT");
    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final JdbcTemplate jdbc;
    private final StudentSupport support;
    private final WarnBatchMapper batchMapper;
    private final WarnRecordMapper recordMapper;
    private final WarnNoticeMapper noticeMapper;
    private final WarnHandleMapper handleMapper;
    private final ObjectMapper objectMapper;

    public WarningService(JdbcTemplate jdbc, StudentSupport support, WarnBatchMapper batchMapper,
                          WarnRecordMapper recordMapper, WarnNoticeMapper noticeMapper,
                          WarnHandleMapper handleMapper, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.support = support;
        this.batchMapper = batchMapper;
        this.recordMapper = recordMapper;
        this.noticeMapper = noticeMapper;
        this.handleMapper = handleMapper;
        this.objectMapper = objectMapper;
    }

    /** 批次分页。 */
    public PageResult<Map<String, Object>> listBatches(PageQuery query, Long termId, String batchType, String status) {
        StringBuilder where = new StringBuilder(" WHERE b.deleted = 0 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append(" AND b.term_id = ? ");
            args.add(termId);
        }
        if (batchType != null && !batchType.isBlank()) {
            where.append(" AND b.batch_type = ? ");
            args.add(batchType);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND b.status = ? ");
            args.add(status);
        }
        String count = "SELECT COUNT(1) FROM warn_batch b " + where;
        String data = "SELECT b.id, b.batch_no AS batchNo, b.term_id AS termId, t.term_code AS termCode, "
                + "b.academic_year AS academicYear, b.batch_type AS batchType, b.start_time AS startTime, "
                + "b.end_time AS endTime, b.status, b.total_students AS totalStudents, "
                + "b.warning_count AS warningCount, b.operator_id AS operatorId, b.remark, b.create_time AS createTime "
                + "FROM warn_batch b LEFT JOIN base_term t ON t.id = b.term_id " + where
                + " ORDER BY b.id DESC";
        return page(query, count, data, args);
    }

    /** 发起一次跑批。 */
    @Transactional
    public Map<String, Object> runBatch(WarningDtos.RunBatchDTO dto) {
        String type = dto.getBatchType() == null ? "" : dto.getBatchType().trim().toUpperCase();
        if (!BATCH_TYPES.contains(type)) {
            throw new BizException(ErrorCode.WARNING_BATCH_TYPE_INVALID);
        }
        Map<String, Object> term = queryTerm(dto.getTermId());
        Long exists = jdbc.queryForObject(
                "SELECT COUNT(1) FROM warn_batch WHERE deleted = 0 AND term_id = ? AND batch_type = ? AND status = 'FINISHED'",
                Long.class, dto.getTermId(), type);
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.WARNING_BATCH_DUPLICATE);
        }

        BigDecimal semesterThreshold = decimalConfig("warning.semester_gpa.threshold", "1.5");
        BigDecimal yearRatio = decimalConfig("warning.year_fail.ratio", "0.50");
        BigDecimal twoYearRatio = decimalConfig("warning.two_year_fail.ratio", "0.25");
        List<Metric> metrics = switch (type) {
            case "SEMESTER" -> semesterMetrics(dto.getTermId());
            case "YEAR" -> yearMetrics(asString(term.get("academicYear")));
            default -> twoYearMetrics();
        };
        List<Hited> hit = new ArrayList<>();
        for (Metric m : metrics) {
            BigDecimal threshold = type.equals("SEMESTER") ? semesterThreshold : type.equals("YEAR") ? yearRatio : twoYearRatio;
            boolean matched = switch (type) {
                case "SEMESTER" -> m.gpa != null && m.gpa.compareTo(threshold) < 0;
                case "YEAR" -> m.totalCredits.compareTo(BigDecimal.ZERO) > 0
                        && m.failedCredits.compareTo(m.totalCredits.multiply(yearRatio).setScale(2, RoundingMode.HALF_UP)) > 0;
                default -> m.totalCredits.compareTo(BigDecimal.ZERO) > 0
                        && m.failedCredits.compareTo(m.totalCredits.multiply(twoYearRatio).setScale(2, RoundingMode.HALF_UP)) >= 0;
            };
            if (matched) {
                hit.add(new Hited(m, threshold));
            }
        }

        LocalDateTime now = LocalDateTime.now();
        WarnBatch batch = new WarnBatch();
        batch.setBatchNo("WB" + now.format(NO_FORMAT) + type.substring(0, 1)
                + ThreadLocalRandom.current().nextInt(100, 999));
        batch.setTermId(dto.getTermId());
        batch.setAcademicYear(asString(term.get("academicYear")));
        batch.setBatchType(type);
        batch.setStartTime(now);
        batch.setEndTime(now);
        batch.setStatus("FINISHED");
        batch.setRuleSnapshot(toJson(Map.of(
                "semesterGpaThreshold", semesterThreshold,
                "yearFailRatio", yearRatio,
                "twoYearFailRatio", twoYearRatio)));
        batch.setTotalStudents(metrics.size());
        batch.setWarningCount(hit.size());
        batch.setOperatorId(support.userId());
        batch.setRemark(dto.getRemark());
        batchMapper.insert(batch);

        for (Hited h : hit) {
            WarnRecord record = new WarnRecord();
            record.setBatchId(batch.getId());
            record.setStudentId(h.metric.studentId);
            record.setWarnType(type.equals("SEMESTER") ? "SCORE_WARNING" : "ACADEMIC_CRISIS");
            record.setLevel(type);
            record.setTermId(dto.getTermId());
            record.setAcademicYear(asString(term.get("academicYear")));
            record.setGpa(h.metric.gpa);
            record.setFailedCredits(h.metric.failedCredits);
            record.setTotalCredits(h.metric.totalCredits);
            record.setRatio(h.metric.ratio());
            record.setThresholdSnapshot(toJson(Map.of(
                    "type", type,
                    "gpa", h.metric.gpa == null ? BigDecimal.ZERO : h.metric.gpa,
                    "failedCredits", h.metric.failedCredits,
                    "totalCredits", h.metric.totalCredits,
                    "threshold", h.threshold)));
            record.setStatus("ACTIVE");
            record.setRemark("系统跑批生成");
            recordMapper.insert(record);
            createDraftNotices(record, now);
        }
        return getBatch(batch.getId());
    }

    /** 批次详情。 */
    public Map<String, Object> getBatch(Long id) {
        Map<String, Object> batch;
        try {
            batch = jdbc.queryForMap(
                    "SELECT b.id, b.batch_no AS batchNo, b.term_id AS termId, t.term_code AS termCode, "
                            + "b.academic_year AS academicYear, b.batch_type AS batchType, b.start_time AS startTime, "
                            + "b.end_time AS endTime, b.status, b.total_students AS totalStudents, "
                            + "b.warning_count AS warningCount, b.rule_snapshot AS ruleSnapshot, b.remark "
                            + "FROM warn_batch b LEFT JOIN base_term t ON t.id = b.term_id WHERE b.id = ? AND b.deleted = 0",
                    id);
        } catch (EmptyResultDataAccessException e) {
            throw new BizException(ErrorCode.WARNING_BATCH_NOT_FOUND);
        }
        Long count = jdbc.queryForObject("SELECT COUNT(1) FROM warn_record WHERE batch_id = ? AND deleted = 0", Long.class, id);
        batch.put("recordCount", count == null ? 0 : count);
        return batch;
    }

    /** 预警记录分页。 */
    public PageResult<Map<String, Object>> listRecords(PageQuery query, Long batchId, Long termId,
                                                       String warnType, String level, String status, String studentNo) {
        StringBuilder where = new StringBuilder(" WHERE r.deleted = 0 ");
        List<Object> args = new ArrayList<>();
        if (batchId != null) {
            where.append(" AND r.batch_id = ? ");
            args.add(batchId);
        }
        if (termId != null) {
            where.append(" AND r.term_id = ? ");
            args.add(termId);
        }
        if (warnType != null && !warnType.isBlank()) {
            where.append(" AND r.warn_type = ? ");
            args.add(warnType);
        }
        if (level != null && !level.isBlank()) {
            where.append(" AND r.level = ? ");
            args.add(level);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND r.status = ? ");
            args.add(status);
        }
        if (studentNo != null && !studentNo.isBlank()) {
            where.append(" AND s.student_no LIKE ? ");
            args.add("%" + studentNo.trim() + "%");
        }
        return recordPage(query, where.toString(), args);
    }

    /** 学生本人预警。 */
    public PageResult<Map<String, Object>> myWarnings(PageQuery query) {
        Long studentId = support.studentId();
        StringBuilder where = new StringBuilder(" WHERE r.deleted = 0 AND r.student_id = " + studentId);
        return recordPage(query, where.toString(), new ArrayList<>());
    }

    private PageResult<Map<String, Object>> recordPage(PageQuery query, String where, List<Object> args) {
        String join = " FROM warn_record r LEFT JOIN warn_batch b ON b.id = r.batch_id "
                + " LEFT JOIN base_student s ON s.id = r.student_id "
                + " LEFT JOIN base_major m ON m.id = s.major_id "
                + " LEFT JOIN base_class c ON c.id = s.class_id "
                + " LEFT JOIN base_term t ON t.id = r.term_id ";
        String count = "SELECT COUNT(1) " + join + where;
        String data = "SELECT r.id, r.batch_id AS batchId, b.batch_no AS batchNo, r.student_id AS studentId, "
                + "s.student_no AS studentNo, s.student_name AS studentName, s.grade_year AS gradeYear, "
                + "m.major_name AS majorName, c.class_name AS className, r.warn_type AS warnType, r.level, "
                + "r.term_id AS termId, t.term_code AS termCode, r.academic_year AS academicYear, r.gpa, "
                + "r.failed_credits AS failedCredits, r.total_credits AS totalCredits, r.ratio, r.status, "
                + "r.handle_remark AS handleRemark, r.create_time AS createTime "
                + join + where + " ORDER BY r.id DESC";
        return page(query, count, data, args);
    }

    /** 记录详情，含通知与跟进。 */
    public Map<String, Object> getRecord(Long id) {
        WarnRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw new BizException(ErrorCode.WARNING_RECORD_NOT_FOUND);
        }
        Map<String, Object> detail;
        try {
            detail = jdbc.queryForMap(
                    "SELECT r.id, r.batch_id AS batchId, b.batch_no AS batchNo, r.student_id AS studentId, "
                            + "s.student_no AS studentNo, s.student_name AS studentName, s.grade_year AS gradeYear, "
                            + "m.major_name AS majorName, c.class_name AS className, r.warn_type AS warnType, r.level, "
                            + "r.term_id AS termId, t.term_code AS termCode, r.academic_year AS academicYear, r.gpa, "
                            + "r.failed_credits AS failedCredits, r.total_credits AS totalCredits, r.ratio, r.status, "
                            + "r.handle_remark AS handleRemark, r.threshold_snapshot AS thresholdSnapshot, r.remark, "
                            + "r.create_time AS createTime "
                            + "FROM warn_record r LEFT JOIN warn_batch b ON b.id = r.batch_id "
                            + "LEFT JOIN base_student s ON s.id = r.student_id "
                            + "LEFT JOIN base_major m ON m.id = s.major_id "
                            + "LEFT JOIN base_class c ON c.id = s.class_id "
                            + "LEFT JOIN base_term t ON t.id = r.term_id WHERE r.id = ? AND r.deleted = 0",
                    id);
        } catch (EmptyResultDataAccessException e) {
            throw new BizException(ErrorCode.WARNING_RECORD_NOT_FOUND);
        }
        detail.put("notices", listNotices(id));
        detail.put("handles", listHandles(id));
        return detail;
    }

    /** 新增跟进并置为已跟进。 */
    @Transactional
    public Map<String, Object> addHandle(Long id, WarningDtos.HandleDTO dto) {
        WarnRecord record = requireRecord(id);
        if ("CLOSED".equals(record.getStatus())) {
            throw new BizException(ErrorCode.WARNING_RECORD_STATUS_INVALID);
        }
        WarnHandle handle = new WarnHandle();
        handle.setWarnId(id);
        handle.setHandlerId(support.userId());
        handle.setHandleType(dto.getHandleType().trim().toUpperCase());
        handle.setContent(dto.getContent().trim());
        handle.setHandleTime(LocalDateTime.now());
        handle.setNextFollowDate(dto.getNextFollowDate());
        handle.setRemark(dto.getRemark());
        handleMapper.insert(handle);

        record.setStatus("HANDLED");
        record.setHandleRemark(dto.getContent().trim());
        recordMapper.updateById(record);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", handle.getId());
        result.put("warnId", handle.getWarnId());
        result.put("handleType", handle.getHandleType());
        result.put("content", handle.getContent());
        result.put("handleTime", handle.getHandleTime());
        result.put("nextFollowDate", handle.getNextFollowDate());
        result.put("status", record.getStatus());
        return result;
    }

    /** 更新预警状态（跟进/关闭）。 */
    @Transactional
    public Map<String, Object> updateStatus(Long id, WarningDtos.StatusDTO dto) {
        WarnRecord record = requireRecord(id);
        String status = dto.getStatus().trim().toUpperCase();
        if (!status.equals("HANDLED") && !status.equals("CLOSED")) {
            throw new BizException(ErrorCode.WARNING_RECORD_STATUS_INVALID);
        }
        if ("CLOSED".equals(record.getStatus())) {
            throw new BizException(ErrorCode.WARNING_RECORD_STATUS_INVALID);
        }
        if ("CLOSED".equals(status)) {
            Long handles = jdbc.queryForObject("SELECT COUNT(1) FROM warn_handle WHERE warn_id = ? AND deleted = 0", Long.class, id);
            if (handles == null || handles == 0) {
                throw new BizException(ErrorCode.WARNING_HANDLE_REQUIRED);
            }
        }
        record.setStatus(status);
        if (dto.getHandleRemark() != null) {
            record.setHandleRemark(dto.getHandleRemark());
        }
        recordMapper.updateById(record);
        return getRecord(id);
    }

    /** 补发通知。 */
    @Transactional
    public Map<String, Object> addNotice(Long id, WarningDtos.NoticeDTO dto) {
        WarnRecord record = requireRecord(id);
        String channel = dto.getChannel().trim().toUpperCase();
        if (!NOTICE_CHANNELS.contains(channel)) {
            throw new BizException(ErrorCode.WARNING_NOTICE_CHANNEL_UNSUPPORTED);
        }
        String targetType = dto.getTargetType().trim().toUpperCase();
        Map<String, Object> student = studentInfo(record.getStudentId());
        WarnNotice notice = new WarnNotice();
        notice.setWarnId(id);
        notice.setTargetType(targetType);
        notice.setChannel(channel);
        notice.setSendStatus("SENT");
        notice.setSendTime(LocalDateTime.now());
        notice.setOperatorId(support.userId());
        notice.setRemark(dto.getRemark());
        switch (targetType) {
            case "STUDENT" -> notice.setTargetUserId(asLong(student.get("userId")));
            case "PARENT" -> notice.setContactMasked(support.mask(asString(student.get("guardianPhone"))));
            case "DEPT" -> notice.setRemark(dto.getRemark() == null ? "系部通知" : dto.getRemark());
            default -> throw new BizException(ErrorCode.WARNING_NOTICE_CHANNEL_UNSUPPORTED);
        }
        noticeMapper.insert(notice);
        return toNoticeMap(notice);
    }

    /** 通知列表。 */
    public List<Map<String, Object>> listNotices(Long warnId) {
        return jdbc.queryForList(
                "SELECT id, warn_id AS warnId, target_type AS targetType, target_user_id AS targetUserId, "
                        + "contact_masked AS contactMasked, channel, send_status AS sendStatus, "
                        + "send_time AS sendTime, operator_id AS operatorId, remark, create_time AS createTime "
                        + "FROM warn_notice WHERE warn_id = ? AND deleted = 0 ORDER BY id", warnId);
    }

    /** 跟进列表。 */
    public List<Map<String, Object>> listHandles(Long warnId) {
        return jdbc.queryForList(
                "SELECT h.id, h.warn_id AS warnId, h.handler_id AS handlerId, u.real_name AS handlerName, "
                        + "h.handle_type AS handleType, h.content, h.handle_time AS handleTime, "
                        + "h.next_follow_date AS nextFollowDate, h.remark "
                        + "FROM warn_handle h LEFT JOIN sys_user u ON u.id = h.handler_id "
                        + "WHERE h.warn_id = ? AND h.deleted = 0 ORDER BY h.id DESC", warnId);
    }

    /** 预警统计。 */
    public Map<String, Object> summary(Long termId) {
        StringBuilder where = new StringBuilder(" WHERE deleted = 0 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append(" AND term_id = ? ");
            args.add(termId);
        }
        Map<String, Object> result = jdbc.queryForMap(
                "SELECT COUNT(1) AS total, "
                        + "COALESCE(SUM(CASE WHEN status = 'ACTIVE' THEN 1 ELSE 0 END), 0) AS active, "
                        + "COALESCE(SUM(CASE WHEN status = 'HANDLED' THEN 1 ELSE 0 END), 0) AS handled, "
                        + "COALESCE(SUM(CASE WHEN status = 'CLOSED' THEN 1 ELSE 0 END), 0) AS closed, "
                        + "COALESCE(SUM(CASE WHEN warn_type = 'SCORE_WARNING' THEN 1 ELSE 0 END), 0) AS scoreWarning, "
                        + "COALESCE(SUM(CASE WHEN warn_type = 'ACADEMIC_CRISIS' THEN 1 ELSE 0 END), 0) AS academicCrisis "
                        + "FROM warn_record " + where, args.toArray());
        List<Map<String, Object>> byTerm = jdbc.queryForList(
                "SELECT term_id AS termId, COUNT(1) AS total FROM warn_record " + where
                        + " GROUP BY term_id ORDER BY term_id DESC", args.toArray());
        result.put("byTerm", byTerm);
        return result;
    }

    // ------------------------------------------------------------------
    // 内部计算
    // ------------------------------------------------------------------

    private List<Metric> semesterMetrics(Long termId) {
        return jdbc.query(
                "SELECT g.student_id AS studentId, "
                        + "ROUND(SUM(g.grade_point * g.credit) / NULLIF(SUM(g.credit), 0), 2) AS gpa, "
                        + "SUM(g.credit) AS totalCredits, 0 AS failedCredits "
                        + "FROM grade_record g WHERE g.deleted = 0 AND g.status = 'PUBLISHED' "
                        + "AND g.is_effective = 1 AND g.term_id = ? AND g.score_mode <> 'TWO_LEVEL' "
                        + "GROUP BY g.student_id",
                (rs, rowNum) -> new Metric(asLong(rs.getObject("studentId")),
                        rs.getBigDecimal("gpa"), BigDecimal.ZERO, decimal(rs.getBigDecimal("totalCredits"))),
                termId);
    }

    private List<Metric> yearMetrics(String academicYear) {
        return jdbc.query(
                "SELECT g.student_id AS studentId, "
                        + "ROUND(SUM(CASE WHEN g.score_mode <> 'TWO_LEVEL' THEN g.grade_point * g.credit ELSE 0 END) "
                        + "/ NULLIF(SUM(CASE WHEN g.score_mode <> 'TWO_LEVEL' THEN g.credit ELSE 0 END), 0), 2) AS gpa, "
                        + "SUM(g.credit) AS totalCredits, "
                        + "SUM(CASE WHEN g.is_pass = 0 THEN g.credit ELSE 0 END) AS failedCredits "
                        + "FROM grade_record g JOIN base_term t ON t.id = g.term_id "
                        + "WHERE g.deleted = 0 AND g.status = 'PUBLISHED' AND g.is_effective = 1 "
                        + "AND t.academic_year = ? GROUP BY g.student_id",
                (rs, rowNum) -> new Metric(asLong(rs.getObject("studentId")),
                        rs.getBigDecimal("gpa"), decimal(rs.getBigDecimal("failedCredits")),
                        decimal(rs.getBigDecimal("totalCredits"))),
                academicYear);
    }

    private List<Metric> twoYearMetrics() {
        return jdbc.query(
                "SELECT g.student_id AS studentId, "
                        + "ROUND(SUM(CASE WHEN g.score_mode <> 'TWO_LEVEL' THEN g.grade_point * g.credit ELSE 0 END) "
                        + "/ NULLIF(SUM(CASE WHEN g.score_mode <> 'TWO_LEVEL' THEN g.credit ELSE 0 END), 0), 2) AS gpa, "
                        + "SUM(g.credit) AS totalCredits, "
                        + "SUM(CASE WHEN g.is_pass = 0 THEN g.credit ELSE 0 END) AS failedCredits "
                        + "FROM grade_record g JOIN base_term t ON t.id = g.term_id "
                        + "JOIN base_student s ON s.id = g.student_id "
                        + "WHERE g.deleted = 0 AND g.status = 'PUBLISHED' AND g.is_effective = 1 "
                        + "AND t.start_date < DATE_ADD(s.enrollment_date, INTERVAL 2 YEAR) "
                        + "GROUP BY g.student_id",
                (rs, rowNum) -> new Metric(asLong(rs.getObject("studentId")),
                        rs.getBigDecimal("gpa"), decimal(rs.getBigDecimal("failedCredits")),
                        decimal(rs.getBigDecimal("totalCredits"))));
    }

    private void createDraftNotices(WarnRecord record, LocalDateTime now) {
        Map<String, Object> student = studentInfo(record.getStudentId());
        WarnNotice toStudent = new WarnNotice();
        toStudent.setWarnId(record.getId());
        toStudent.setTargetType("STUDENT");
        toStudent.setTargetUserId(asLong(student.get("userId")));
        toStudent.setChannel("PORTAL");
        toStudent.setSendStatus("SENT");
        toStudent.setSendTime(now);
        toStudent.setRemark("预警站内通知");
        noticeMapper.insert(toStudent);

        WarnNotice toParent = new WarnNotice();
        toParent.setWarnId(record.getId());
        toParent.setTargetType("PARENT");
        toParent.setContactMasked(support.mask(asString(student.get("guardianPhone"))));
        toParent.setChannel("PRINT");
        toParent.setSendStatus("PENDING");
        toParent.setRemark("家长通知打印件，待导出/打印");
        noticeMapper.insert(toParent);

        WarnNotice toDept = new WarnNotice();
        toDept.setWarnId(record.getId());
        toDept.setTargetType("DEPT");
        toDept.setChannel("PORTAL");
        toDept.setSendStatus("PENDING");
        toDept.setRemark("系部：" + asString(student.get("deptName")));
        noticeMapper.insert(toDept);
    }

    private Map<String, Object> studentInfo(Long studentId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT s.user_id AS userId, s.guardian_phone AS guardianPhone, s.student_no AS studentNo, "
                        + "s.student_name AS studentName, d.dept_name AS deptName "
                        + "FROM base_student s LEFT JOIN sys_dept d ON d.id = s.dept_id WHERE s.id = ? LIMIT 1",
                studentId);
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    private WarnRecord requireRecord(Long id) {
        WarnRecord record = recordMapper.selectById(id);
        if (record == null) {
            throw new BizException(ErrorCode.WARNING_RECORD_NOT_FOUND);
        }
        return record;
    }

    private Map<String, Object> queryTerm(Long termId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, term_code AS termCode, academic_year AS academicYear FROM base_term "
                        + "WHERE id = ? AND deleted = 0 LIMIT 1", termId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.TERM_NOT_ACTIVE);
        }
        return rows.get(0);
    }

    private PageResult<Map<String, Object>> page(PageQuery query, String countSql, String dataSql, List<Object> args) {
        Map<String, Object> page = support.page(countSql, dataSql, args, query.getPageNum(), query.getPageSize());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.get("records");
        long total = ((Number) page.get("total")).longValue();
        return PageResult.of(records, total, query.getPageNum(), query.getPageSize());
    }

    private BigDecimal decimalConfig(String key, String def) {
        try {
            return new BigDecimal(support.config(key, def));
        } catch (NumberFormatException e) {
            return new BigDecimal(def);
        }
    }

    private BigDecimal decimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(value.toString());
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, Object> toNoticeMap(WarnNotice notice) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", notice.getId());
        map.put("warnId", notice.getWarnId());
        map.put("targetType", notice.getTargetType());
        map.put("targetUserId", notice.getTargetUserId());
        map.put("contactMasked", notice.getContactMasked());
        map.put("channel", notice.getChannel());
        map.put("sendStatus", notice.getSendStatus());
        map.put("sendTime", notice.getSendTime());
        map.put("remark", notice.getRemark());
        return map;
    }

    private record Metric(Long studentId, BigDecimal gpa, BigDecimal failedCredits, BigDecimal totalCredits) {
        BigDecimal ratio() {
            if (totalCredits == null || totalCredits.compareTo(BigDecimal.ZERO) <= 0) {
                return BigDecimal.ZERO;
            }
            return failedCredits.divide(totalCredits, 4, RoundingMode.HALF_UP);
        }
    }

    private record Hited(Metric metric, BigDecimal threshold) {
    }
}