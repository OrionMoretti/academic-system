package com.fdzcxy.jwc.academic.minor.service;

import com.fdzcxy.jwc.academic.minor.dto.MinorDtos;
import com.fdzcxy.jwc.academic.minor.entity.AppExtendStudy;
import com.fdzcxy.jwc.academic.minor.mapper.AppExtendStudyMapper;
import com.fdzcxy.jwc.academic.minor.support.MinorSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 辅修/微专业延长修读申请。
 * 规则：项目已通过、当前未超过最长学习年限、延长不超过配置年限（默认 1 年）。
 */
@Service
public class MinorExtendService {

    private final MinorSupport support;
    private final JdbcTemplate jdbc;
    private final AppExtendStudyMapper mapper;

    public MinorExtendService(MinorSupport support, JdbcTemplate jdbc, AppExtendStudyMapper mapper) {
        this.support = support;
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    /** 学生提交延长申请。 */
    @Transactional
    public Long apply(MinorDtos.ExtendCreateDTO dto) {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        Long approved = jdbc.queryForObject("""
                SELECT COUNT(*) FROM minor_apply
                WHERE deleted = 0 AND student_id = ? AND status = 'APPROVED'
                """, Long.class, studentId);
        if (approved == null || approved == 0) {
            throw new BizException(ErrorCode.MINOR_EXTEND_NOT_ELIGIBLE);
        }
        LocalDate requested;
        try {
            requested = LocalDate.parse(dto.getRequestedEndDate());
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "截止日期格式应为 yyyy-MM-dd");
        }
        LocalDate currentMax = MinorSupport.localDate(student.get("maxStudyEndDate"));
        if (currentMax == null) {
            LocalDate enrollment = MinorSupport.localDate(student.get("enrollmentDate"));
            BigDecimal duration = MinorSupport.decimal(student.get("standardDuration"));
            currentMax = (enrollment == null ? LocalDate.now() : enrollment)
                    .plusYears(duration == null ? 4 : duration.intValue());
        }
        if (!requested.isAfter(currentMax)) {
            throw new BizException(ErrorCode.MINOR_EXTEND_NOT_ELIGIBLE, "申请截止日期必须晚于当前最长学习年限截止日");
        }
        int maxYears = support.configInt("minor.extend.max_years", 1);
        if (requested.isAfter(currentMax.plusYears(maxYears))) {
            throw new BizException(ErrorCode.MINOR_EXTEND_LIMIT);
        }
        Long pending = jdbc.queryForObject("""
                SELECT COUNT(*) FROM app_extend_study
                WHERE deleted = 0 AND student_id = ? AND extend_type = 'MINOR' AND status = 'PENDING'
                """, Long.class, studentId);
        if (pending != null && pending > 0) {
            throw new BizException(ErrorCode.MINOR_EXTEND_DUPLICATE);
        }
        AppExtendStudy entity = new AppExtendStudy();
        entity.setApplyNo(MinorSupport.applyNo("EXT"));
        entity.setStudentId(studentId);
        entity.setExtendType("MINOR");
        entity.setCurrentMaxEndDate(currentMax);
        entity.setRequestedEndDate(requested);
        entity.setReason(dto.getReason());
        entity.setStatus("PENDING");
        entity.setApplyTime(LocalDateTime.now());
        mapper.insert(entity);
        return entity.getId();
    }

    /** 我的延长申请。 */
    public List<Map<String, Object>> myExtends() {
        Long studentId = MinorSupport.asLong(support.student().get("id"));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, apply_no, extend_type, current_max_end_date, requested_end_date,
                       reason, status, apply_time, finish_time, remark
                FROM app_extend_study
                WHERE deleted = 0 AND student_id = ? AND extend_type = 'MINOR'
                ORDER BY id DESC
                """, studentId);
        return rows.stream().map(MinorSupport::camel).toList();
    }

    /** 学生撤回。 */
    @Transactional
    public void withdraw(Long id) {
        AppExtendStudy entity = require(id);
        Long studentId = MinorSupport.asLong(support.student().get("id"));
        if (!studentId.equals(entity.getStudentId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!"PENDING".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.MINOR_EXTEND_STATUS);
        }
        entity.setStatus("WITHDRAWN");
        entity.setFinishTime(LocalDateTime.now());
        mapper.updateById(entity);
    }

    /** 管理端分页。 */
    public PageResult<Map<String, Object>> page(String status, String keyword, long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE a.deleted = 0 AND a.extend_type = 'MINOR'");
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            where.append(" AND a.status = ?");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (s.student_no LIKE ? OR s.student_name LIKE ?)");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        String from = """
                FROM app_extend_study a
                JOIN base_student s ON s.id = a.student_id AND s.deleted = 0
                """;
        long total = jdbc.queryForObject("SELECT COUNT(*) " + from + where, Long.class, args.toArray());
        args.add(pageSize);
        args.add((Math.max(pageNum, 1) - 1) * pageSize);
        List<Map<String, Object>> records = jdbc.queryForList("""
                SELECT a.id, a.apply_no, a.student_id, s.student_no, s.student_name,
                       a.current_max_end_date, a.requested_end_date, a.reason, a.status,
                       a.apply_time, a.finish_time, a.remark
                """ + from + where + " ORDER BY a.id DESC LIMIT ? OFFSET ?", args.toArray());
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> row : records) {
            rows.add(MinorSupport.camel(row));
        }
        return PageResult.of(rows, total, pageNum, pageSize);
    }

    /** 审批通过：更新学生最长学习年限截止日。 */
    @Transactional
    public void approve(Long id) {
        AppExtendStudy entity = require(id);
        if (!"PENDING".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.MINOR_EXTEND_STATUS);
        }
        entity.setStatus("APPROVED");
        entity.setFinishTime(LocalDateTime.now());
        entity.setRemark("管理员审批通过");
        mapper.updateById(entity);
        jdbc.update("""
                UPDATE base_student SET max_study_end_date = ?, update_time = NOW()
                WHERE deleted = 0 AND id = ?
                """, entity.getRequestedEndDate(), entity.getStudentId());
    }

    /** 审批驳回。 */
    @Transactional
    public void reject(Long id, String comment) {
        AppExtendStudy entity = require(id);
        if (!"PENDING".equals(entity.getStatus())) {
            throw new BizException(ErrorCode.MINOR_EXTEND_STATUS);
        }
        entity.setStatus("REJECTED");
        entity.setFinishTime(LocalDateTime.now());
        entity.setRemark(comment == null || comment.isBlank() ? "管理员驳回" : comment);
        mapper.updateById(entity);
    }

    /** 详情。 */
    public AppExtendStudy require(Long id) {
        AppExtendStudy entity = mapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.EXTEND_APPLY_NOT_FOUND);
        }
        return entity;
    }
}