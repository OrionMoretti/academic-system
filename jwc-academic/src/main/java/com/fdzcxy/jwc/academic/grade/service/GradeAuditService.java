package com.fdzcxy.jwc.academic.grade.service;

import com.fdzcxy.jwc.academic.grade.dto.GradeDtos;
import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 成绩提交批次：系部初审 → 教务复审并发布。
 */
@Service
@RequiredArgsConstructor
public class GradeAuditService {

    private final JdbcTemplate jdbc;
    private final GradeSupport support;
    private final GradeSettlementService settlement;

    public PageResult<Map<String, Object>> batches(String status, Long termId, Long classId,
                                                   long pageNum, long pageSize) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM grade_submit_batch b LEFT JOIN teach_class c ON c.id=b.class_id "
                + "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_term t ON t.id=b.term_id "
                + "LEFT JOIN base_teacher bt ON bt.id=b.teacher_id WHERE b.deleted=0 ");
        if (status != null && !status.isBlank()) {
            where.append("AND b.status=? ");
            args.add(status);
        }
        if (termId != null) {
            where.append("AND b.term_id=? ");
            args.add(termId);
        }
        if (classId != null) {
            where.append("AND b.class_id=? ");
            args.add(classId);
        }
        String countSql = "SELECT COUNT(*)" + where;
        String dataSql = "SELECT b.id,b.batch_no batchNo,b.class_id classId,c.class_code classCode,"
                + "co.course_name courseName,b.teacher_id teacherId,bt.teacher_name teacherName,b.term_id termId,"
                + "t.term_code termName,b.student_count studentCount,b.status,b.submit_time submitTime,"
                + "b.dept_audit_by deptAuditBy,b.dept_audit_time deptAuditTime,b.dept_comment deptComment,"
                + "b.academic_audit_by academicAuditBy,b.academic_audit_time academicAuditTime,"
                + "b.academic_comment academicComment " + where + "ORDER BY b.id DESC";
        return support.page(countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> batchDetail(Long id) {
        List<Map<String, Object>> rows = support.list(
                "SELECT b.*,c.class_code classCode,co.course_name courseName,t.term_code termName "
                        + "FROM grade_submit_batch b LEFT JOIN teach_class c ON c.id=b.class_id "
                        + "LEFT JOIN base_course co ON co.id=c.course_id LEFT JOIN base_term t ON t.id=b.term_id "
                        + "WHERE b.deleted=0 AND b.id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.GRADE_BATCH_NOT_FOUND);
        }
        Map<String, Object> result = new LinkedHashMap<>(rows.get(0));
        result.put("records", support.list(
                "SELECT g.id,s.student_no studentNo,s.student_name studentName,g.total_score totalScore,"
                        + "g.level_result levelResult,g.grade_point gradePoint,g.is_pass isPass,g.status,g.remark "
                        + "FROM grade_record g JOIN base_student s ON s.id=g.student_id "
                        + "WHERE g.deleted=0 AND g.submit_batch_id=? ORDER BY s.student_no", id));
        return result;
    }

    @Transactional
    public void deptAudit(Long batchId, GradeDtos.AuditDTO dto) {
        Map<String, Object> batch = batch(batchId);
        int updated = jdbc.update("UPDATE grade_submit_batch SET status='DEPT_APPROVED',dept_audit_by=?,"
                        + "dept_audit_time=NOW(),dept_comment=?,version=version+1 WHERE id=? AND status='SUBMITTED'",
                support.userId(), dto == null ? null : dto.getComment(), batchId);
        if (updated == 0) {
            throw new BizException(ErrorCode.GRADE_BATCH_STATUS, "批次状态不是待系部初审");
        }
        markRecords(batchId, "DEPT_AUDITED", null);
    }

    @Transactional
    public void academicAudit(Long batchId, GradeDtos.AuditDTO dto) {
        int updated = jdbc.update("UPDATE grade_submit_batch SET status='ACADEMIC_APPROVED',"
                        + "academic_audit_by=?,academic_audit_time=NOW(),academic_comment=?,version=version+1 "
                        + "WHERE id=? AND status='DEPT_APPROVED'",
                support.userId(), dto == null ? null : dto.getComment(), batchId);
        if (updated == 0) {
            throw new BizException(ErrorCode.GRADE_BATCH_STATUS, "批次状态不是待教务复审");
        }
        markRecords(batchId, "PUBLISHED", "PUBLISH");
        Long classId = support.asLong(batch(batchId).get("class_id"), 0);
        settlement.settleClass(classId);
    }

    @Transactional
    public void reject(Long batchId, GradeDtos.AuditDTO dto) {
        Map<String, Object> batch = batch(batchId);
        String status = support.str(batch.get("status"));
        if (!List.of("SUBMITTED", "DEPT_APPROVED").contains(status)) {
            throw new BizException(ErrorCode.GRADE_BATCH_STATUS);
        }
        jdbc.update("UPDATE grade_submit_batch SET status='REJECTED',academic_comment=?,"
                + "academic_audit_by=?,academic_audit_time=NOW(),version=version+1 WHERE id=?",
                dto == null ? null : dto.getComment(), support.userId(), batchId);
        markRecords(batchId, "DRAFT", "REJECT");
        jdbc.update("UPDATE grade_record SET submit_batch_id=NULL WHERE submit_batch_id=? AND deleted=0", batchId);
    }

    private void markRecords(Long batchId, String status, String action) {
        List<Map<String, Object>> records = support.list(
                "SELECT id FROM grade_record WHERE deleted=0 AND submit_batch_id=?", batchId);
        for (Map<String, Object> r : records) {
            Long id = support.asLong(r.get("id"), 0);
            jdbc.update("UPDATE grade_record SET status=?,audit_time=NOW(),update_by=? WHERE id=?",
                    status, support.userId(), id);
            if (action != null) {
                support.log(id, action, null, null, "批次 " + batchId + " 审核流转");
            }
        }
    }

    public Map<String, Object> batch(Long id) {
        List<Map<String, Object>> rows = support.list(
                "SELECT * FROM grade_submit_batch WHERE deleted=0 AND id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.GRADE_BATCH_NOT_FOUND);
        }
        return rows.get(0);
    }

    public List<Map<String, Object>> export(Long batchId) {
        batch(batchId);
        return support.list(
                "SELECT s.student_no studentNo,s.student_name studentName,g.usual_score usualScore,"
                        + "g.midterm_score midtermScore,g.experiment_score experimentScore,"
                        + "g.final_score finalScore,g.total_score totalScore,g.level_result levelResult,"
                        + "g.grade_point gradePoint,g.is_pass isPass,g.remark "
                        + "FROM grade_record g JOIN base_student s ON s.id=g.student_id "
                        + "WHERE g.deleted=0 AND g.submit_batch_id=? ORDER BY s.student_no", batchId);
    }
}
