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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 成绩修改申请：教师/管理员申请 → 系部初审 → 教务复审。
 */
@Service
@RequiredArgsConstructor
public class GradeChangeService {

    private final JdbcTemplate jdbc;
    private final GradeSupport support;
    private final GradeCalculator calculator;
    private final GradeRecordService recordService;
    private final GradeSettlementService settlement;

    public PageResult<Map<String, Object>> applies(String status, Long classId, long pageNum, long pageSize) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM grade_change_apply a "
                + "LEFT JOIN base_student s ON s.id=a.student_id LEFT JOIN base_course co ON co.id="
                + "(SELECT course_id FROM grade_record WHERE id=a.grade_id) "
                + "LEFT JOIN teach_class c ON c.id=a.class_id "
                + "LEFT JOIN sys_user u ON u.id=a.applicant_id WHERE a.deleted=0 ");
        if (status != null && !status.isBlank()) {
            where.append("AND a.status=? ");
            args.add(status);
        }
        if (classId != null) {
            where.append("AND a.class_id=? ");
            args.add(classId);
        }
        String countSql = "SELECT COUNT(*)" + where;
        String dataSql = "SELECT a.*,s.student_no studentNo,s.student_name studentName,co.course_name courseName,"
                + "c.class_code classCode,u.real_name applicantName " + where + "ORDER BY a.id DESC";
        return support.page(countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> apply = apply(id);
        Map<String, Object> result = new LinkedHashMap<>(apply);
        result.put("gradeLogs", support.list(
                "SELECT action,before_json beforeJson,after_json afterJson,operator_id operatorId,"
                        + "operate_time operateTime,remark FROM grade_record_log WHERE grade_id=? "
                        + "ORDER BY id DESC", apply.get("grade_id")));
        return result;
    }

    @Transactional
    public Long apply(GradeDtos.ChangeApplyDTO dto) {
        if (dto.getGradeId() == null || dto.getReason() == null || dto.getReason().isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "成绩修改申请必须填写原因");
        }
        Map<String, Object> grade = recordService.grade(dto.getGradeId());
        if (!"PUBLISHED".equals(String.valueOf(grade.get("status")))) {
            throw new BizException(ErrorCode.GRADE_STATUS_INVALID, "只有已发布成绩可以申请修改");
        }
        Long classId = support.asLong(grade.get("class_id"), 0);
        support.assertClassAccess(classId);
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM grade_change_apply WHERE deleted=0 "
                + "AND grade_id=? AND status IN('PENDING','DEPT_APPROVED')", Long.class, dto.getGradeId());
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.GRADE_CHANGE_DUPLICATE);
        }
        String scoreMode = support.str(grade.get("score_mode"));
        BigDecimal newScore = dto.getNewTotalScore();
        String newLevel = dto.getNewLevelResult();
        if ("FIVE_LEVEL".equals(scoreMode) || "TWO_LEVEL".equals(scoreMode)) {
            if (newLevel == null || newLevel.isBlank()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "等级制成绩必须填写新等级");
            }
            if ("FIVE_LEVEL".equals(scoreMode)
                    && !List.of("EXCELLENT", "GOOD", "MEDIUM", "PASS", "FAIL").contains(newLevel)) {
                throw new BizException(ErrorCode.SCORE_MODE_INVALID);
            }
            if ("TWO_LEVEL".equals(scoreMode)
                    && !List.of("QUALIFIED", "UNQUALIFIED").contains(newLevel)) {
                throw new BizException(ErrorCode.SCORE_MODE_INVALID);
            }
        } else {
            if (newScore == null || newScore.compareTo(BigDecimal.ZERO) < 0
                    || newScore.compareTo(new BigDecimal("100")) > 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "新成绩必须在 0-100 之间");
            }
        }
        BigDecimal oldPoint = support.decimal(grade.get("grade_point"), BigDecimal.ZERO);
        BigDecimal newPoint = calculator.point(scoreMode, newScore, newLevel);
        String applyNo = support.changeNo();
        jdbc.update("INSERT INTO grade_change_apply(apply_no,grade_id,class_id,student_id,old_total_score,"
                        + "new_total_score,new_level_result,old_grade_point,new_grade_point,reason,attachment_file_id,"
                        + "status,applicant_id,apply_time,create_by,update_by) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?,'PENDING',?,NOW(),?,?)",
                applyNo, dto.getGradeId(), classId, grade.get("student_id"), grade.get("total_score"),
                newScore, newLevel, oldPoint, newPoint, dto.getReason(), dto.getAttachmentFileId(),
                support.userId(), support.userId(), support.userId());
        Long id = jdbc.queryForObject("SELECT id FROM grade_change_apply WHERE apply_no=?", Long.class, applyNo);
        support.log(dto.getGradeId(), "CHANGE_APPLY", null, null,
                "成绩修改申请 " + applyNo + "：" + dto.getReason());
        return id;
    }

    @Transactional
    public void deptAudit(Long id, GradeDtos.ChangeAuditDTO dto) {
        Map<String, Object> apply = apply(id);
        if (!"PENDING".equals(String.valueOf(apply.get("status")))) {
            throw new BizException(ErrorCode.GRADE_CHANGE_AUDIT_LEVEL);
        }
        boolean approve = "APPROVE".equalsIgnoreCase(dto.getDecision());
        String status = approve ? "DEPT_APPROVED" : "REJECTED";
        int updated = jdbc.update("UPDATE grade_change_apply SET status=?,dept_audit_by=?,dept_audit_time=NOW(),"
                        + "dept_audit_comment=?,finish_time=IF(?='REJECTED',NOW(),NULL),update_by=? "
                        + "WHERE id=? AND status='PENDING'",
                status, support.userId(), dto.getComment(), status, support.userId(), id);
        if (updated == 0) {
            throw new BizException(ErrorCode.GRADE_CHANGE_AUDIT_LEVEL);
        }
        support.log(support.asLong(apply.get("grade_id"), 0),
                approve ? "CHANGE_DEPT_APPROVE" : "CHANGE_DEPT_REJECT", null, null, dto.getComment());
    }

    @Transactional
    public void academicAudit(Long id, GradeDtos.ChangeAuditDTO dto) {
        Map<String, Object> apply = apply(id);
        if (!"DEPT_APPROVED".equals(String.valueOf(apply.get("status")))) {
            throw new BizException(ErrorCode.GRADE_CHANGE_AUDIT_LEVEL);
        }
        boolean approve = "APPROVE".equalsIgnoreCase(dto.getDecision());
        if (!approve) {
            jdbc.update("UPDATE grade_change_apply SET status='REJECTED',academic_audit_by=?,"
                            + "academic_audit_time=NOW(),academic_audit_comment=?,finish_time=NOW(),update_by=? "
                            + "WHERE id=? AND status='DEPT_APPROVED'",
                    support.userId(), dto.getComment(), support.userId(), id);
            support.log(support.asLong(apply.get("grade_id"), 0), "CHG_ACAD_REJECT",
                    null, null, dto.getComment());
            return;
        }
        Long gradeId = support.asLong(apply.get("grade_id"), 0);
        Map<String, Object> grade = recordService.grade(gradeId);
        String scoreMode = support.str(grade.get("score_mode"));
        BigDecimal newScore = support.decimal(apply.get("new_total_score"));
        String newLevel = support.str(apply.get("new_level_result"));
        if (newLevel.isBlank() && apply.get("new_level_result") != null) {
            newLevel = support.str(apply.get("new_level_result"));
        }
        BigDecimal point = support.decimal(apply.get("new_grade_point"), BigDecimal.ZERO);
        boolean pass = calculator.isPass(scoreMode, newScore, newLevel);
        BigDecimal archive = "MAKEUP".equals(support.str(grade.get("record_type")))
                ? calculator.archive("MAKEUP", newScore, pass) : newScore;
        jdbc.update("UPDATE grade_record SET total_score=COALESCE(?,total_score),level_result=COALESCE(?,level_result),"
                        + "grade_point=?,is_pass=?,archive_score=?,update_by=? WHERE id=?",
                newScore, newLevel.isBlank() ? null : newLevel, point, pass ? 1 : 0, archive,
                support.userId(), gradeId);
        jdbc.update("UPDATE grade_change_apply SET status='APPROVED',academic_audit_by=?,"
                        + "academic_audit_time=NOW(),academic_audit_comment=?,finish_time=NOW(),update_by=? "
                        + "WHERE id=? AND status='DEPT_APPROVED'",
                support.userId(), dto.getComment(), support.userId(), id);
        support.log(gradeId, "CHG_ACAD_APPROVE", null, null, dto.getComment());
        settlement.recalculate(support.asLong(grade.get("student_id"), 0),
                support.asLong(grade.get("course_id"), 0));
        settlement.rebuildGpa(support.asLong(grade.get("student_id"), 0));
    }

    @Transactional
    public void withdraw(Long id) {
        Map<String, Object> apply = apply(id);
        if (!support.userId().equals(support.asLong(apply.get("applicant_id"), -1))) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        int updated = jdbc.update("UPDATE grade_change_apply SET status='WITHDRAWN',finish_time=NOW(),"
                + "update_by=? WHERE id=? AND status='PENDING'", support.userId(), id);
        if (updated == 0) {
            throw new BizException(ErrorCode.GRADE_CHANGE_AUDIT_LEVEL, "只有待系部初审的申请可以撤回");
        }
    }

    public Map<String, Object> apply(Long id) {
        List<Map<String, Object>> rows = support.list(
                "SELECT * FROM grade_change_apply WHERE deleted=0 AND id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.GRADE_CHANGE_NOT_FOUND);
        }
        return rows.get(0);
    }
}