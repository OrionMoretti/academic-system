package com.fdzcxy.jwc.academic.minor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fdzcxy.jwc.academic.minor.dto.MinorDtos;
import com.fdzcxy.jwc.academic.minor.entity.MinorApply;
import com.fdzcxy.jwc.academic.minor.entity.MinorProgram;
import com.fdzcxy.jwc.academic.minor.mapper.MinorApplyMapper;
import com.fdzcxy.jwc.academic.minor.mapper.MinorProgramMapper;
import com.fdzcxy.jwc.academic.minor.support.MinorSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 辅修/微专业申请与资格服务。
 */
@Service
public class MinorApplicationService {

    private final MinorProgramMapper programMapper;
    private final MinorApplyMapper applyMapper;
    private final MinorSupport support;
    private final JdbcTemplate jdbc;

    public MinorApplicationService(MinorProgramMapper programMapper,
                                   MinorApplyMapper applyMapper,
                                   MinorSupport support,
                                   JdbcTemplate jdbc) {
        this.programMapper = programMapper;
        this.applyMapper = applyMapper;
        this.support = support;
        this.jdbc = jdbc;
    }

    /** 学生可见项目：已发布且在申请窗口内，附资格摘要。 */
    public List<Map<String, Object>> availablePrograms() {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        BigDecimal gpa = currentGpa(studentId);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT p.id, p.program_code, p.program_name, p.program_type, p.dept_id,
                       p.required_credits, p.gpa_threshold, p.apply_start_time, p.apply_end_time,
                       p.study_duration_years, p.status, p.description,
                       (SELECT COUNT(*) FROM minor_program_course c WHERE c.deleted = 0 AND c.program_id = p.id) AS course_count,
                       (SELECT a.status FROM minor_apply a WHERE a.deleted = 0 AND a.student_id = ? AND a.program_id = p.id ORDER BY a.id DESC LIMIT 1) AS applied_status
                FROM minor_program p
                WHERE p.deleted = 0 AND p.status = 'PUBLISHED'
                ORDER BY p.id DESC
                """, studentId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = MinorSupport.camel(row);
            item.put("gpa", gpa);
            item.put("threshold", thresholdFor(row));
            item.put("inWindow", inWindow(row));
            item.put("eligible", gpa.compareTo(thresholdFor(row)) >= 0);
            result.add(item);
        }
        return result;
    }

    /** 学生资格预检。 */
    public Map<String, Object> eligibility(Long programId) {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        MinorProgram program = requireProgram(programId);
        BigDecimal gpa = currentGpa(studentId);
        BigDecimal threshold = threshold(program);
        List<String> reasons = new ArrayList<>();
        if (!"PUBLISHED".equals(program.getStatus())) {
            reasons.add("项目未发布或已关闭");
        }
        LocalDateTime now = LocalDateTime.now();
        if (program.getApplyStartTime() != null && now.isBefore(program.getApplyStartTime())) {
            reasons.add("未到申请开始时间");
        }
        if (program.getApplyEndTime() != null && now.isAfter(program.getApplyEndTime())) {
            reasons.add("已过申请截止时间");
        }
        if (gpa.compareTo(threshold) < 0) {
            reasons.add("累计GPA " + gpa.stripTrailingZeros().toPlainString()
                    + " 低于项目门槛 " + threshold.stripTrailingZeros().toPlainString());
        }
        Long approved = jdbc.queryForObject("""
                SELECT COUNT(*) FROM minor_apply
                WHERE deleted = 0 AND student_id = ? AND status = 'APPROVED'
                """, Long.class, studentId);
        if (approved != null && approved > 0) {
            reasons.add("已有有效的辅修/微专业项目");
        }
        List<Map<String, Object>> existing = jdbc.queryForList("""
                SELECT id, status FROM minor_apply
                WHERE deleted = 0 AND student_id = ? AND program_id = ?
                ORDER BY id DESC LIMIT 1
                """, studentId, programId);
        if (!existing.isEmpty() && "PENDING".equals(existing.get(0).get("status"))) {
            reasons.add("该项目已有待审核申请");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("programId", programId);
        result.put("programName", program.getProgramName());
        result.put("programType", program.getProgramType());
        result.put("gpa", gpa);
        result.put("threshold", threshold);
        result.put("eligible", reasons.isEmpty());
        result.put("reasons", reasons);
        result.put("existingStatus", existing.isEmpty() ? null : existing.get(0).get("status"));
        return result;
    }

    /** 提交申请；驳回/撤回后复用原申请行。 */
    @Transactional
    public Long submit(MinorDtos.ApplyCreateDTO dto) {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        MinorProgram program = requireProgram(dto.getProgramId());
        Map<String, Object> check = eligibility(dto.getProgramId());
        @SuppressWarnings("unchecked")
        List<String> reasons = (List<String>) check.get("reasons");
        if (reasons != null && !reasons.isEmpty()) {
            String code = reasons.stream().anyMatch(r -> r.contains("GPA")) ? "42214" : "42331";
            String msg = String.join("；", reasons);
            if ("42214".equals(code)) {
                throw new BizException(ErrorCode.GPA_NOT_ENOUGH, msg);
            }
            throw new BizException(ErrorCode.MINOR_APPLY_WINDOW, msg);
        }
        MinorApply existing = applyMapper.selectOne(new LambdaQueryWrapper<MinorApply>()
                .eq(MinorApply::getStudentId, studentId)
                .eq(MinorApply::getProgramId, dto.getProgramId())
                .orderByDesc(MinorApply::getId)
                .last("LIMIT 1"));
        BigDecimal gpa = currentGpa(studentId);
        if (existing != null) {
            if ("PENDING".equals(existing.getStatus())) {
                throw new BizException(ErrorCode.MINOR_APPLY_DUPLICATE);
            }
            if ("APPROVED".equals(existing.getStatus())) {
                throw new BizException(ErrorCode.MINOR_ACTIVE_PROGRAM_EXISTS);
            }
            existing.setApplyNo(MinorSupport.applyNo("MA"));
            existing.setApplyType(program.getProgramType());
            existing.setGpaSnapshot(gpa);
            existing.setStatus("PENDING");
            existing.setApplyTime(LocalDateTime.now());
            existing.setFinishTime(null);
            existing.setRemark(dto.getRemark());
            applyMapper.updateById(existing);
            return existing.getId();
        }
        MinorApply apply = new MinorApply();
        apply.setApplyNo(MinorSupport.applyNo("MA"));
        apply.setStudentId(studentId);
        apply.setProgramId(program.getId());
        apply.setApplyType(program.getProgramType());
        apply.setGpaSnapshot(gpa);
        apply.setStatus("PENDING");
        apply.setApplyTime(LocalDateTime.now());
        apply.setRemark(dto.getRemark());
        applyMapper.insert(apply);
        return apply.getId();
    }

    /** 我的申请列表。 */
    public List<Map<String, Object>> myApplies() {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.id, a.apply_no, a.program_id, a.apply_type, a.gpa_snapshot, a.status,
                       a.apply_time, a.finish_time, a.remark,
                       p.program_code, p.program_name, p.required_credits, p.gpa_threshold
                FROM minor_apply a
                JOIN minor_program p ON p.id = a.program_id AND p.deleted = 0
                WHERE a.deleted = 0 AND a.student_id = ?
                ORDER BY a.id DESC
                """, studentId);
        return rows.stream().map(MinorSupport::camel).toList();
    }

    /** 我的已通过项目。 */
    public List<Map<String, Object>> myPrograms() {
        Map<String, Object> student = support.student();
        Long studentId = MinorSupport.asLong(student.get("id"));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.id AS apply_id, a.apply_no, a.program_id, a.apply_type, a.gpa_snapshot,
                       a.status, a.finish_time,
                       p.program_code, p.program_name, p.program_type, p.required_credits,
                       p.gpa_threshold, p.status AS program_status
                FROM minor_apply a
                JOIN minor_program p ON p.id = a.program_id AND p.deleted = 0
                WHERE a.deleted = 0 AND a.student_id = ? AND a.status = 'APPROVED'
                ORDER BY a.id DESC
                """, studentId);
        return rows.stream().map(MinorSupport::camel).toList();
    }

    /** 申请详情：学生只能看自己的。 */
    public Map<String, Object> detail(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.*, s.student_no, s.student_name, p.program_code, p.program_name,
                       p.program_type, p.required_credits, p.gpa_threshold
                FROM minor_apply a
                JOIN base_student s ON s.id = a.student_id AND s.deleted = 0
                JOIN minor_program p ON p.id = a.program_id AND p.deleted = 0
                WHERE a.deleted = 0 AND a.id = ?
                """, id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.MINOR_APPLY_NOT_FOUND);
        }
        Map<String, Object> row = MinorSupport.camel(rows.get(0));
        if (!support.isAdmin()) {
            Map<String, Object> student = support.student();
            if (MinorSupport.longVal(student.get("id")) != MinorSupport.longVal(row.get("studentId"))) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
        }
        return row;
    }

    /** 学生撤回：仅 PENDING。 */
    @Transactional
    public void withdraw(Long id) {
        Map<String, Object> student = support.student();
        MinorApply apply = require(id);
        if (!Long.valueOf(MinorSupport.longVal(student.get("id"))).equals(apply.getStudentId())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw new BizException(ErrorCode.MINOR_APPLY_STATUS);
        }
        apply.setStatus("WITHDRAWN");
        apply.setFinishTime(LocalDateTime.now());
        applyMapper.updateById(apply);
    }

    /** 管理端申请分页。 */
    public Map<String, Object> page(Long programId, String status, String keyword,
                                    Integer pageNum, Integer pageSize) {
        StringBuilder where = new StringBuilder(" WHERE a.deleted = 0 ");
        List<Object> args = new ArrayList<>();
        if (programId != null) {
            where.append(" AND a.program_id = ? ");
            args.add(programId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND a.status = ? ");
            args.add(status.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (s.student_no LIKE ? OR s.student_name LIKE ? OR p.program_name LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        String countSql = """
                SELECT COUNT(*) FROM minor_apply a
                JOIN base_student s ON s.id = a.student_id AND s.deleted = 0
                JOIN minor_program p ON p.id = a.program_id AND p.deleted = 0
                """ + where;
        String dataSql = """
                SELECT a.id, a.apply_no, a.student_id, a.program_id, a.apply_type, a.gpa_snapshot,
                       a.status, a.apply_time, a.finish_time, a.remark,
                       s.student_no, s.student_name, p.program_code, p.program_name,
                       p.program_type, p.required_credits, p.gpa_threshold
                FROM minor_apply a
                JOIN base_student s ON s.id = a.student_id AND s.deleted = 0
                JOIN minor_program p ON p.id = a.program_id AND p.deleted = 0
                """ + where + " ORDER BY a.id DESC";
        return support.page(countSql, dataSql, args, pageNum, pageSize);
    }

    /** 教务审核通过。 */
    @Transactional
    public void approve(Long id) {
        MinorApply apply = require(id);
        if (!"PENDING".equals(apply.getStatus())) {
            throw new BizException(ErrorCode.MINOR_APPLY_STATUS);
        }
        Long other = jdbc.queryForObject("""
                SELECT COUNT(*) FROM minor_apply
                WHERE deleted = 0 AND student_id = ? AND status = 'APPROVED' AND id <> ?
                """, Long.class, apply.getStudentId(), id);
        if (other != null && other > 0) {
            throw new BizException(ErrorCode.MINOR_ACTIVE_PROGRAM_EXISTS);
        }
        int updated = applyMapper.update(null, new LambdaUpdateWrapper<MinorApply>()
                .eq(MinorApply::getId, id)
                .eq(MinorApply::getStatus, "PENDING")
                .set(MinorApply::getStatus, "APPROVED")
                .set(MinorApply::getFinishTime, LocalDateTime.now()));
        if (updated == 0) {
            throw new BizException(ErrorCode.MINOR_APPLY_STATUS);
        }
    }

    /** 教务驳回。 */
    @Transactional
    public void reject(Long id, String comment) {
        if (comment == null || comment.isBlank()) {
            throw new BizException(ErrorCode.BIZ_RULE, "驳回必须填写审核意见");
        }
        MinorApply apply = require(id);
        if (!"PENDING".equals(apply.getStatus())) {
            throw new BizException(ErrorCode.MINOR_APPLY_STATUS);
        }
        String remark = "审核人#" + support.userId() + "：" + comment.trim();
        int updated = applyMapper.update(null, new LambdaUpdateWrapper<MinorApply>()
                .eq(MinorApply::getId, id)
                .eq(MinorApply::getStatus, "PENDING")
                .set(MinorApply::getStatus, "REJECTED")
                .set(MinorApply::getFinishTime, LocalDateTime.now())
                .set(MinorApply::getRemark, remark));
        if (updated == 0) {
            throw new BizException(ErrorCode.MINOR_APPLY_STATUS);
        }
    }

    /** 项目统计。 */
    public Map<String, Object> stats() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("programCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM minor_program WHERE deleted = 0", Long.class));
        result.put("publishedCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM minor_program WHERE deleted = 0 AND status = 'PUBLISHED'", Long.class));
        result.put("applyCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM minor_apply WHERE deleted = 0", Long.class));
        result.put("approvedCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM minor_apply WHERE deleted = 0 AND status = 'APPROVED'", Long.class));
        result.put("selectionCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM enroll_selection WHERE deleted = 0 AND apply_type = 'MINOR' AND status = 'SELECTED'",
                Long.class));
        return result;
    }

    public BigDecimal currentGpa(Long studentId) {
        List<BigDecimal> rows = jdbc.queryForList("""
                SELECT gpa FROM stu_gpa_snapshot
                WHERE deleted = 0 AND student_id = ? AND stat_type = 'CUMULATIVE'
                ORDER BY id DESC LIMIT 1
                """, BigDecimal.class, studentId);
        return rows.isEmpty() || rows.get(0) == null ? BigDecimal.ZERO : rows.get(0);
    }

    private MinorProgram requireProgram(Long id) {
        MinorProgram program = programMapper.selectById(id);
        if (program == null) {
            throw new BizException(ErrorCode.MINOR_PROGRAM_NOT_FOUND);
        }
        return program;
    }

    private MinorApply require(Long id) {
        MinorApply apply = applyMapper.selectById(id);
        if (apply == null) {
            throw new BizException(ErrorCode.MINOR_APPLY_NOT_FOUND);
        }
        return apply;
    }

    private BigDecimal threshold(MinorProgram program) {
        if (program.getGpaThreshold() != null) {
            return program.getGpaThreshold();
        }
        return threshold(program.getProgramType());
    }

    private BigDecimal thresholdFor(Map<String, Object> row) {
        Object value = row.get("gpa_threshold");
        if (value != null) {
            return MinorSupport.decimal(value);
        }
        return threshold(MinorSupport.str(row.get("program_type")));
    }

    private BigDecimal threshold(String programType) {
        if ("MINOR_DEGREE".equals(programType)) {
            return support.configDecimal("minor.degree.gpa_threshold", "3.0");
        }
        if ("MICRO".equals(programType)) {
            return support.configDecimal("minor.micro.gpa_threshold", "2.5");
        }
        return support.configDecimal("minor.course.gpa_threshold", "2.5");
    }

    private boolean inWindow(Map<String, Object> row) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = MinorSupport.dateTime(row.get("apply_start_time"));
        LocalDateTime end = MinorSupport.dateTime(row.get("apply_end_time"));
        return (start == null || !now.isBefore(start)) && (end == null || !now.isAfter(end));
    }
}