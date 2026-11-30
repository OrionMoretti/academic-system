package com.fdzcxy.jwc.academic.exam.service;

import com.fdzcxy.jwc.academic.exam.dto.ExamDtos;
import com.fdzcxy.jwc.academic.exam.entity.ExamSpecialApply;
import com.fdzcxy.jwc.academic.exam.mapper.ExamSpecialApplyMapper;
import com.fdzcxy.jwc.academic.exam.support.ExamSupport;
import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 补考报名与缓考申请服务。
 *
 * <p>补考规则：只允许前一学期理论课、不及格、非旷考、课程允许补考，且未安排过补考；
 * 缓考规则：开考前 3 天申请、附证明、每学期不超过配置门数、与补考同场。</p>
 */
@Service
@RequiredArgsConstructor
public class ExamSpecialService {

    private final ExamSupport support;
    private final GradeSupport gradeSupport;
    private final ExamSpecialApplyMapper applyMapper;
    private final JdbcTemplate jdbc;

    /** 补考/缓考可申请课程。 */
    public List<Map<String, Object>> eligible(Long studentId, String applyType) {
        if ("MAKEUP".equalsIgnoreCase(applyType)) {
            return eligibleMakeup(studentId);
        }
        if ("DELAY".equalsIgnoreCase(applyType)) {
            return eligibleDelay(studentId);
        }
        throw new BizException(ErrorCode.BIZ_RULE, "未知申请类型");
    }

    private List<Map<String, Object>> eligibleMakeup(Long studentId) {
        Long prevTerm = previousTermId();
        return support.list(
                "SELECT gr.id gradeId,gr.class_id AS classId,gr.term_id AS termId,gr.total_score AS totalScore,"
                        + "tc.class_code AS classCode,co.id AS courseId,co.course_code AS courseCode,"
                        + "co.course_name AS courseName,co.credit,co.is_public_basic AS isPublicBasic "
                        + "FROM grade_record gr JOIN teach_class tc ON tc.id=gr.class_id "
                        + "JOIN base_course co ON co.id=tc.course_id "
                        + "WHERE gr.deleted=0 AND gr.student_id=? AND gr.status='PUBLISHED' AND gr.is_effective=1 "
                        + "AND gr.is_pass=0 AND gr.exam_status NOT IN ('ABSENT','CHEAT') AND tc.term_id=? "
                        + "AND co.assess_type='EXAM' AND co.makeup_allowed=1 "
                        + "AND NOT EXISTS(SELECT 1 FROM exam_special_apply a WHERE a.deleted=0 AND a.student_id=gr.student_id "
                        + "AND a.class_id=gr.class_id AND a.apply_type='MAKEUP' AND a.status IN ('PENDING','APPROVED')) "
                        + "ORDER BY co.course_code", studentId, prevTerm);
    }

    private List<Map<String, Object>> eligibleDelay(Long studentId) {
        LocalDate today = LocalDate.now();
        return support.list(
                "SELECT es.exam_id AS examId,e.exam_no AS examNo,e.exam_name AS examName,"
                        + "DATE_FORMAT(e.exam_date,'%Y-%m-%d') examDate,DATE_FORMAT(e.start_time,'%H:%i') startTime,"
                        + "DATE_FORMAT(e.end_time,'%H:%i') endTime,e.class_id AS classId,tc.class_code AS classCode,"
                        + "co.course_name AS courseName,DATEDIFF(e.exam_date,CURDATE()) daysLeft "
                        + "FROM exam_student es JOIN exam_arrangement e ON e.id=es.exam_id "
                        + "LEFT JOIN teach_class tc ON tc.id=e.class_id LEFT JOIN base_course co ON co.id=e.course_id "
                        + "WHERE es.deleted=0 AND e.deleted=0 AND es.student_id=? AND e.status='PUBLISHED' "
                        + "AND e.exam_type='FINAL' AND e.exam_date>=? "
                        + "AND NOT EXISTS(SELECT 1 FROM exam_special_apply a WHERE a.deleted=0 AND a.student_id=es.student_id "
                        + "AND a.exam_id=e.id AND a.apply_type='DELAY' AND a.status IN ('PENDING','APPROVED')) "
                        + "ORDER BY e.exam_date,e.start_time", studentId, today);
    }

    private Long previousTermId() {
        Map<String, Object> term = support.first(
                "SELECT id FROM base_term WHERE deleted=0 AND start_date < "
                        + "(SELECT start_date FROM base_term WHERE deleted=0 AND id=?) "
                        + "ORDER BY start_date DESC LIMIT 1", support.currentTermId());
        if (term == null) {
            throw new BizException(ErrorCode.BIZ_RULE, "没有上一学期数据");
        }
        return support.asLong(term.get("id"), 0L);
    }

    public PageResult<Map<String, Object>> page(String applyType, String status, String keyword,
                                                long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE a.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (!support.isAdmin()) {
            where.append(" AND a.student_id=? ");
            args.add(support.studentId());
        }
        if (applyType != null && !applyType.isBlank()) {
            where.append(" AND a.apply_type=? ");
            args.add(applyType);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND a.status=? ");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (a.apply_no LIKE ? OR st.student_no LIKE ? OR st.student_name LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        String from = " FROM exam_special_apply a JOIN base_student st ON st.id=a.student_id "
                + "LEFT JOIN teach_class tc ON tc.id=a.class_id LEFT JOIN base_course co ON co.id=tc.course_id "
                + "LEFT JOIN exam_arrangement e ON e.id=a.exam_id ";
        String countSql = "SELECT COUNT(*) " + from + where;
        String dataSql = "SELECT a.id,a.apply_no AS applyNo,a.student_id AS studentId,a.class_id AS classId,"
                + "a.term_id AS termId,a.apply_type AS applyType,a.reason,a.status,a.exam_id AS examId,"
                + "DATE_FORMAT(a.apply_time,'%Y-%m-%d %H:%i:%s') applyTime,"
                + "DATE_FORMAT(a.audit_time,'%Y-%m-%d %H:%i:%s') auditTime,a.audit_by AS auditBy,"
                + "a.audit_comment AS auditComment,st.student_no AS studentNo,st.student_name AS studentName,"
                + "tc.class_code AS classCode,co.course_name AS courseName,e.exam_name AS examName "
                + from + where + " ORDER BY a.id DESC";
        return gradeSupport.page(countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long id) {
        Map<String, Object> row = support.first(
                "SELECT a.*,st.student_no,st.student_name,tc.class_code,co.course_name,e.exam_name "
                        + "FROM exam_special_apply a JOIN base_student st ON st.id=a.student_id "
                        + "LEFT JOIN teach_class tc ON tc.id=a.class_id LEFT JOIN base_course co ON co.id=tc.course_id "
                        + "LEFT JOIN exam_arrangement e ON e.id=a.exam_id WHERE a.deleted=0 AND a.id=?", id);
        if (row == null) {
            throw new BizException(ErrorCode.SPECIAL_APPLY_NOT_FOUND);
        }
        if (!support.isAdmin() && !support.studentId().equals(support.asLong(row.get("student_id"), 0L))) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        return row;
    }

    @Transactional
    public Long apply(ExamDtos.SpecialApplyDTO dto) {
        Long studentId = support.studentId();
        String type = dto.getApplyType().toUpperCase();
        if (!"MAKEUP".equals(type) && !"DELAY".equals(type)) {
            throw new BizException(ErrorCode.BIZ_RULE, "申请类型只能是 MAKEUP 或 DELAY");
        }
        if ("MAKEUP".equals(type)) {
            boolean ok = eligibleMakeup(studentId).stream()
                    .anyMatch(r -> support.asLong(r.get("classId"), 0L) == dto.getClassId());
            if (!ok) {
                throw new BizException(ErrorCode.MAKEUP_NOT_ELIGIBLE);
            }
        } else {
            LocalDate today = LocalDate.now();
            if (dto.getExamId() == null) {
                throw new BizException(ErrorCode.DELAY_NOT_ELIGIBLE, "请选择要申请缓考的考试");
            }
            Map<String, Object> exam = support.first(
                    "SELECT e.* FROM exam_arrangement e WHERE e.deleted=0 AND e.status='PUBLISHED' "
                            + "AND e.exam_type='FINAL' AND e.id=? AND EXISTS(SELECT 1 FROM exam_student s "
                            + "WHERE s.deleted=0 AND s.exam_id=e.id AND s.student_id=?)",
                    dto.getExamId(), studentId);
            if (exam == null) {
                throw new BizException(ErrorCode.DELAY_NOT_ELIGIBLE, "没有可申请缓考的考试");
            }
            if (dto.getClassId() == null && exam.get("class_id") != null) {
                dto.setClassId(support.asLong(exam.get("class_id"), 0L));
            }
            dto.setTermId(support.asLong(exam.get("term_id"), dto.getTermId()));
            LocalDate examDate = support.date(exam.get("exam_date"));
            if (examDate == null || ChronoUnit.DAYS.between(today, examDate) < 3) {
                throw new BizException(ErrorCode.DELAY_NOT_ELIGIBLE, "缓考须在开考前 3 天申请");
            }
            int max = gradeSupport.configInt("exam.delay.max_courses", 3);
            long applied = support.count(
                    "SELECT COUNT(*) FROM exam_special_apply WHERE deleted=0 AND student_id=? AND term_id=? "
                            + "AND apply_type='DELAY' AND status IN ('PENDING','APPROVED')",
                    studentId, dto.getTermId());
            if (applied >= max) {
                throw new BizException(ErrorCode.DELAY_LIMIT);
            }
        }
        long exists = support.count(
                "SELECT COUNT(*) FROM exam_special_apply WHERE deleted=0 AND student_id=? AND class_id=? "
                        + "AND apply_type=? AND status IN ('PENDING','APPROVED')",
                studentId, dto.getClassId(), type);
        if (exists > 0) {
            throw new BizException(ErrorCode.SPECIAL_APPLY_STATUS, "该课程已有待审/已通过的申请");
        }
        ExamSpecialApply apply = new ExamSpecialApply();
        apply.setApplyNo(support.genNo("SP"));
        apply.setStudentId(studentId);
        apply.setClassId(dto.getClassId());
        apply.setTermId(dto.getTermId());
        apply.setApplyType(type);
        apply.setReason(dto.getReason());
        apply.setAttachmentFileId(dto.getAttachmentFileId());
        apply.setStatus("PENDING");
        apply.setApplyTime(LocalDateTime.now());
        applyMapper.insert(apply);
        return apply.getId();
    }

    @Transactional
    public void withdraw(Long id) {
        ExamSpecialApply apply = applyMapper.selectById(id);
        if (apply == null) {
            throw new BizException(ErrorCode.SPECIAL_APPLY_NOT_FOUND);
        }
        if (!support.studentId().equals(apply.getStudentId()) || !"PENDING".equals(apply.getStatus())) {
            throw new BizException(ErrorCode.SPECIAL_APPLY_STATUS);
        }
        apply.setStatus("WITHDRAWN");
        apply.setFinishTime(LocalDateTime.now());
        applyMapper.updateById(apply);
    }

    @Transactional
    public void audit(Long id, ExamDtos.SpecialAuditDTO dto) {
        ExamSpecialApply apply = applyMapper.selectById(id);
        if (apply == null) {
            throw new BizException(ErrorCode.SPECIAL_APPLY_NOT_FOUND);
        }
        if (!"PENDING".equals(apply.getStatus())) {
            throw new BizException(ErrorCode.SPECIAL_APPLY_STATUS, "只有待审核申请可以审批");
        }
        String decision = dto.getDecision() == null ? "" : dto.getDecision().toUpperCase();
        if (!"APPROVE".equals(decision) && !"REJECT".equals(decision)) {
            throw new BizException(ErrorCode.BIZ_RULE, "审核结论只能是 APPROVE/REJECT");
        }
        apply.setStatus("APPROVE".equals(decision) ? "APPROVED" : "REJECTED");
        apply.setAuditBy(support.userId());
        apply.setAuditTime(LocalDateTime.now());
        apply.setAuditComment(dto.getComment());
        apply.setFinishTime(LocalDateTime.now());
        if (dto.getExamId() != null) {
            apply.setExamId(dto.getExamId());
        }
        applyMapper.updateById(apply);
    }

    @Transactional
    public void batchAudit(ExamDtos.SpecialBatchAuditDTO dto) {
        for (Long id : dto.getIds()) {
            ExamDtos.SpecialAuditDTO one = new ExamDtos.SpecialAuditDTO();
            one.setDecision(dto.getDecision());
            one.setComment(dto.getComment());
            audit(id, one);
        }
    }

    public Map<String, Object> statistics(Long termId) {
        Long t = termId == null ? support.currentTermId() : termId;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("termId", t);
        result.put("makeupPending", support.count(
                "SELECT COUNT(*) FROM exam_special_apply WHERE deleted=0 AND term_id=? AND apply_type='MAKEUP' "
                        + "AND status='PENDING'", t));
        result.put("delayPending", support.count(
                "SELECT COUNT(*) FROM exam_special_apply WHERE deleted=0 AND term_id=? AND apply_type='DELAY' "
                        + "AND status='PENDING'", t));
        return result;
    }
}