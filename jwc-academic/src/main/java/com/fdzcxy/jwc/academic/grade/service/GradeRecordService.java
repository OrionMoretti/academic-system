package com.fdzcxy.jwc.academic.grade.service;

import com.fdzcxy.jwc.academic.grade.dto.GradeDtos;
import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * 成绩录入：考核方案、分项成绩、总评预览、整班提交。
 */
@Service
@RequiredArgsConstructor
public class GradeRecordService {

    private final JdbcTemplate jdbc;
    private final GradeSupport support;
    private final GradeConfigService configService;
    private final GradeCalculator calculator;
    private final ObjectMapper objectMapper;

    public List<Map<String, Object>> classes(Long termId) {
        Long tid = termId == null ? support.currentTermId() : termId;
        List<Object> args = new ArrayList<>();
        String sql = "SELECT c.id classId,c.class_code classCode,c.class_name className,c.course_id courseId,"
                + "co.course_code courseCode,co.course_name courseName,co.score_mode scoreMode,co.assess_type assessType,"
                + "co.credit credit,c.selected_count selectedCount,c.term_id termId,t.term_code termName,"
                + "c.status,(SELECT b.status FROM grade_submit_batch b WHERE b.class_id=c.id AND b.deleted=0 "
                + "ORDER BY b.id DESC LIMIT 1) batchStatus "
                + "FROM teach_class c LEFT JOIN base_course co ON co.id=c.course_id "
                + "LEFT JOIN base_term t ON t.id=c.term_id WHERE c.deleted=0 AND c.term_id=? ";
        args.add(tid);
        if (!support.isAdmin()) {
            sql += "AND (c.main_teacher_id=? OR EXISTS(SELECT 1 FROM teach_class_teacher tct "
                    + "WHERE tct.class_id=c.id AND tct.deleted=0 AND tct.teacher_id=?)) ";
            Long teacherId = support.teacherId();
            args.add(teacherId);
            args.add(teacherId);
        }
        sql += "ORDER BY c.class_code";
        return support.list(sql, args.toArray());
    }

    public Map<String, Object> students(Long classId) {
        support.assertClassAccess(classId);
        Map<String, Object> cls = support.classInfo(classId);
        List<Map<String, Object>> rows = support.list(
                "SELECT es.student_id studentId,s.student_no studentNo,s.student_name studentName,"
                        + "g.id gradeId,g.usual_score usualScore,g.midterm_score midtermScore,"
                        + "g.experiment_score experimentScore,g.final_score finalScore,g.total_score totalScore,"
                        + "g.grade_point gradePoint,g.level_result levelResult,g.is_pass isPass,g.status,"
                        + "g.exam_status examStatus,g.midterm_absent midtermAbsent,g.record_type recordType,"
                        + "g.attempt_no attemptNo,g.version "
                        + "FROM enroll_selection es JOIN base_student s ON s.id=es.student_id "
                        + "LEFT JOIN grade_record g ON g.deleted=0 AND g.class_id=es.class_id AND g.student_id=es.student_id "
                        + "WHERE es.deleted=0 AND es.class_id=? AND es.status='SELECTED' "
                        + "ORDER BY s.student_no", classId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("classId", classId);
        result.put("className", cls.get("class_name"));
        result.put("courseName", cls.get("course_name"));
        result.put("scoreMode", cls.get("score_mode"));
        result.put("assessType", cls.get("assess_type"));
        result.put("students", rows);
        return result;
    }

    public List<Map<String, Object>> components(Long classId) {
        support.assertClassAccess(classId);
        return support.list(
                "SELECT gcs.student_id studentId,s.student_no studentNo,s.student_name studentName,"
                        + "gcs.component_type componentType,gcs.score,gcs.remark "
                        + "FROM grade_component_score gcs JOIN base_student s ON s.id=gcs.student_id "
                        + "WHERE gcs.deleted=0 AND gcs.class_id=? ORDER BY s.student_no,gcs.component_type", classId);
    }

    @Transactional
    public int saveComponents(GradeDtos.ComponentSaveDTO dto) {
        if (dto.getClassId() == null || dto.getComponentType() == null || dto.getItems() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "分项成绩参数不完整");
        }
        support.assertClassAccess(dto.getClassId());
        Map<String, Object> cls = support.classInfo(dto.getClassId());
        int count = 0;
        for (GradeDtos.Item item : dto.getItems()) {
            if (item.getStudentId() == null) {
                continue;
            }
            Long gradeId = ensureRecord(cls, item.getStudentId());
            Map<String, Object> grade = jdbc.queryForMap(
                    "SELECT status FROM grade_record WHERE id=? AND deleted=0", gradeId);
            if (!support.isAdmin() && !"DRAFT".equals(grade.get("status"))) {
                throw new BizException(ErrorCode.GRADE_STATUS_INVALID, "已提交成绩不能再修改");
            }
            if (item.getScore() != null) {
                BigDecimal full = componentFull(dto.getClassId(), dto.getComponentType());
                if (item.getScore().compareTo(BigDecimal.ZERO) < 0
                        || item.getScore().compareTo(full) > 0) {
                    throw new BizException(ErrorCode.BIZ_RULE,
                            "分项成绩超出范围：" + dto.getComponentType());
                }
            }
            List<Map<String, Object>> existing = support.list(
                    "SELECT id FROM grade_component_score WHERE deleted=0 AND class_id=? "
                            + "AND student_id=? AND component_type=?", dto.getClassId(), item.getStudentId(),
                    dto.getComponentType());
            if (existing.isEmpty()) {
                jdbc.update("INSERT INTO grade_component_score(class_id,student_id,component_type,score,"
                                + "recorded_by,recorded_time,create_by,update_by) VALUES(?,?,?,?,?,NOW(),?,?)",
                        dto.getClassId(), item.getStudentId(), dto.getComponentType(), item.getScore(),
                        support.userId(), support.userId(), support.userId());
            } else {
                jdbc.update("UPDATE grade_component_score SET score=?,recorded_by=?,recorded_time=NOW(),"
                                + "update_by=? WHERE id=?", item.getScore(), support.userId(),
                        support.userId(), existing.get(0).get("id"));
            }
            syncComponentColumn(gradeId, dto.getComponentType(), item.getScore());
            count++;
        }
        return count;
    }

    /** 总评预览：按当前已录分项计算，不落库。 */
    public Map<String, Object> calculate(Long classId) {
        support.assertClassAccess(classId);
        Map<String, Object> cls = support.classInfo(classId);
        List<Map<String, Object>> configs = configService.effectiveConfigs(classId);
        String scoreMode = support.str(cls.get("score_mode"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> stu : roster(classId)) {
            Map<String, BigDecimal> comps = componentsOf(classId, support.asLong(stu.get("studentId"), 0));
            Map<String, Object> r = new LinkedHashMap<>(stu);
            if ("FIVE_LEVEL".equals(scoreMode) || "TWO_LEVEL".equals(scoreMode)) {
                rows.add(r);
                continue;
            }
            try {
                BigDecimal total = calculator.calcTotal(configs, comps);
                boolean pass = calculator.isPass(scoreMode, total, null);
                BigDecimal point = calculator.point(scoreMode, total, null);
                r.put("totalScore", total);
                r.put("gradePoint", point);
                r.put("isPass", pass ? 1 : 0);
                r.put("error", null);
            } catch (BizException e) {
                r.put("totalScore", null);
                r.put("gradePoint", null);
                r.put("isPass", 0);
                r.put("error", e.getMessage());
            }
            rows.add(r);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("classId", classId);
        result.put("scoreMode", scoreMode);
        result.put("configs", configs);
        result.put("students", rows);
        return result;
    }

    public void updateExamStatus(Long recordId, GradeDtos.ExamStatusDTO dto) {
        Map<String, Object> grade = grade(recordId);
        support.assertClassAccess(support.asLong(grade.get("class_id"), 0));
        if (!"DRAFT".equals(String.valueOf(grade.get("status")))) {
            throw new BizException(ErrorCode.GRADE_STATUS_INVALID);
        }
        String before = json(grade);
        Integer midtermAbsent = dto.getMidtermAbsent() == null ? 0 : dto.getMidtermAbsent();
        jdbc.update("UPDATE grade_record SET exam_status=?,midterm_absent=?,update_by=? WHERE id=?",
                dto.getExamStatus() == null ? "NORMAL" : dto.getExamStatus(),
                midtermAbsent, support.userId(), recordId);
        if (midtermAbsent == 1) {
            Map<String, Object> cls = support.classInfo(support.asLong(grade.get("class_id"), 0));
            List<Map<String, Object>> configs = configService.effectiveConfigs(
                    support.asLong(grade.get("class_id"), 0));
            BigDecimal base = calculator.midtermAbsentBase(configs,
                    componentsOf(support.asLong(grade.get("class_id"), 0),
                            support.asLong(grade.get("student_id"), 0)));
            jdbc.update("UPDATE grade_record SET total_score=?,grade_point=0,is_pass=0,"
                            + "archive_remark='期中旷考，过程总评×0.9',update_by=? WHERE id=?",
                    base.multiply(new BigDecimal("0.9")).setScale(0, java.math.RoundingMode.HALF_UP),
                    support.userId(), recordId);
            try {
                jdbc.update("INSERT INTO grade_record_log(grade_id,action,after_json,operator_id,operate_time,remark) "
                                + "VALUES(?,?,?,?,NOW(),?)",
                        recordId, "MIDTERM_ABSENT",
                        "{\"midtermAbsent\":1,\"base\":" + base + "}", support.userId(),
                        "期中旷考，按过程总评×0.9生成补考基数");
            } catch (Exception ignored) {
                // 日志失败不影响业务
            }
        }
        support.log(recordId, "EXAM_STATUS", before, null, dto.getReason());
    }

    public PageResult<Map<String, Object>> records(Long termId, Long classId, Long courseId, String status,
                                                   long pageNum, long pageSize) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM grade_record g LEFT JOIN base_student s ON s.id=g.student_id "
                + "LEFT JOIN base_course co ON co.id=g.course_id LEFT JOIN teach_class tc ON tc.id=g.class_id "
                + "LEFT JOIN base_term t ON t.id=g.term_id WHERE g.deleted=0 ");
        if (termId != null) {
            where.append("AND g.term_id=? ");
            args.add(termId);
        }
        if (classId != null) {
            where.append("AND g.class_id=? ");
            args.add(classId);
        }
        if (courseId != null) {
            where.append("AND g.course_id=? ");
            args.add(courseId);
        }
        if (status != null && !status.isBlank()) {
            where.append("AND g.status=? ");
            args.add(status);
        }
        if (!support.isAdmin() && support.isTeacher()) {
            Long teacherId = support.teacherId();
            where.append("AND (tc.main_teacher_id=? OR EXISTS(SELECT 1 FROM teach_class_teacher tct "
                    + "WHERE tct.class_id=g.class_id AND tct.deleted=0 AND tct.teacher_id=?)) ");
            args.add(teacherId);
            args.add(teacherId);
        }
        String countSql = "SELECT COUNT(*)" + where;
        String dataSql = "SELECT g.id,g.student_id studentId,s.student_no studentNo,s.student_name studentName,"
                + "g.class_id classId,tc.class_code className,co.course_code courseCode,co.course_name courseName,"
                + "g.term_id termId,t.term_code termName,g.total_score totalScore,g.grade_point gradePoint,"
                + "g.level_result levelResult,g.is_pass isPass,g.score_mode scoreMode,g.record_type recordType,"
                + "g.attempt_no attemptNo,g.status,g.exam_status examStatus,g.is_effective isEffective,"
                + "g.archive_score archiveScore,g.archive_remark archiveRemark,g.version " + where
                + "ORDER BY g.update_time DESC";
        return support.page(countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long recordId) {
        Map<String, Object> grade = grade(recordId);
        if (!support.isAdmin()) {
            support.assertClassAccess(support.asLong(grade.get("class_id"), 0));
        }
        Map<String, Object> result = new LinkedHashMap<>(grade);
        result.put("logs", support.list(
                "SELECT id,action,before_json beforeJson,after_json afterJson,operator_id operatorId,"
                        + "operate_time operateTime,remark FROM grade_record_log WHERE grade_id=? "
                        + "AND deleted=0 ORDER BY id DESC", recordId));
        return result;
    }

    @Transactional
    public void updateRecord(Long recordId, GradeDtos.RecordUpdateDTO dto) {
        Map<String, Object> grade = grade(recordId);
        support.assertClassAccess(support.asLong(grade.get("class_id"), 0));
        if (!"DRAFT".equals(String.valueOf(grade.get("status")))) {
            throw new BizException(ErrorCode.GRADE_STATUS_INVALID);
        }
        String scoreMode = String.valueOf(grade.get("score_mode"));
        if ("TWO_LEVEL".equals(scoreMode) && dto.getLevelResult() != null
                && !dto.getLevelResult().isBlank()
                && !List.of("QUALIFIED", "UNQUALIFIED").contains(dto.getLevelResult())) {
            throw new BizException(ErrorCode.SCORE_MODE_INVALID);
        }
        if ("FIVE_LEVEL".equals(scoreMode) && dto.getLevelResult() != null
                && !dto.getLevelResult().isBlank()
                && !List.of("EXCELLENT", "GOOD", "MEDIUM", "PASS", "FAIL").contains(dto.getLevelResult())) {
            throw new BizException(ErrorCode.SCORE_MODE_INVALID);
        }
        String level = dto.getLevelResult() == null
                ? String.valueOf(grade.get("level_result")) : dto.getLevelResult();
        BigDecimal point = calculator.point(scoreMode, support.decimal(grade.get("total_score")), level);
        int pass = calculator.isPass(scoreMode, support.decimal(grade.get("total_score")), level) ? 1 : 0;
        jdbc.update("UPDATE grade_record SET level_result=?,exam_status=?,midterm_absent=?,grade_point=?,"
                        + "is_pass=?,remark=?,update_by=? WHERE id=?",
                level, dto.getExamStatus() == null ? grade.get("exam_status") : dto.getExamStatus(),
                dto.getMidtermAbsent() == null ? grade.get("midterm_absent") : dto.getMidtermAbsent(),
                point, pass, dto.getRemark() == null ? grade.get("remark") : dto.getRemark(),
                support.userId(), recordId);
        support.log(recordId, "UPDATE", json(grade), null, "教师修改未提交成绩");
    }

    public Map<String, Object> options(Long termId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("terms", support.list("SELECT id,term_code termCode,academic_year academicYear,term_no termNo "
                + "FROM base_term WHERE deleted=0 ORDER BY id DESC"));
        Long tid = termId == null ? support.currentTermId() : termId;
        result.put("classes", classes(tid));
        result.put("courses", support.list("SELECT id,course_code courseCode,course_name courseName "
                + "FROM base_course WHERE deleted=0 AND status=1 ORDER BY course_code"));
        return result;
    }

    @Transactional
    public Long submitClass(Long classId) {
        support.assertClassAccess(classId);
        Map<String, Object> cls = support.classInfo(classId);
        Long termId = support.asLong(cls.get("term_id"), 0);
        if (!"OPEN".equals(String.valueOf(cls.get("status")))) {
            throw new BizException(ErrorCode.BIZ_RULE, "教学班未开放，不能提交成绩");
        }
        List<Map<String, Object>> batches = support.list(
                "SELECT id,status FROM grade_submit_batch WHERE deleted=0 AND class_id=? "
                        + "AND status IN('SUBMITTED','DEPT_APPROVED') LIMIT 1", classId);
        if (!batches.isEmpty()) {
            throw new BizException(ErrorCode.GRADE_BATCH_STATUS, "该教学班已有未办结批次");
        }
        List<Map<String, Object>> roster = roster(classId);
        if (roster.isEmpty()) {
            throw new BizException(ErrorCode.GRADE_PUBLISH_EMPTY, "教学班没有选课学生");
        }
        String scoreMode = support.str(cls.get("score_mode"));
        List<Map<String, Object>> configs = configService.effectiveConfigs(classId);
        for (Map<String, Object> stu : roster) {
            Long studentId = support.asLong(stu.get("studentId"), 0);
            Long gradeId = ensureRecord(cls, studentId);
            Map<String, Object> grade = grade(gradeId);
            String status = support.str(grade.get("status"));
            if (!"DRAFT".equals(status)) {
                throw new BizException(ErrorCode.GRADE_STATUS_INVALID, "存在非草稿成绩，不能提交");
            }
            if ("FIVE_LEVEL".equals(scoreMode) || "TWO_LEVEL".equals(scoreMode)) {
                String level = support.str(grade.get("level_result"));
                if (level.isBlank()) {
                    throw new BizException(ErrorCode.GRADE_COMPONENT_MISSING,
                            "学生 " + stu.get("studentNo") + " 未录入等级成绩");
                }
                BigDecimal point = calculator.point(scoreMode, null, level);
                int pass = calculator.isPass(scoreMode, null, level) ? 1 : 0;
                jdbc.update("UPDATE grade_record SET grade_point=?,is_pass=?,status='SUBMITTED',"
                                + "submitted_time=NOW(),teacher_id=?,update_by=? WHERE id=?",
                        point, pass, support.teacherId(), support.userId(), gradeId);
            } else {
                Map<String, BigDecimal> comps = componentsOf(classId, studentId);
                BigDecimal total = calculator.calcTotal(configs, comps);
                boolean pass = calculator.isPass(scoreMode, total, null);
                BigDecimal point = calculator.point(scoreMode, total, null);
                jdbc.update("UPDATE grade_record SET total_score=?,grade_point=?,is_pass=?,status='SUBMITTED',"
                                + "submitted_time=NOW(),teacher_id=?,update_by=? WHERE id=?",
                        total, point, pass ? 1 : 0, support.teacherId(), support.userId(), gradeId);
            }
            support.log(gradeId, "SUBMIT", null, null, "整班提交");
        }
        String batchNo = support.batchNo(termId, classId);
        jdbc.update("INSERT INTO grade_submit_batch(batch_no,class_id,teacher_id,term_id,student_count,status,"
                        + "submit_time,create_by,update_by) VALUES(?,?,?,?,?,'SUBMITTED',NOW(),?,?)",
                batchNo, classId, support.teacherId(), termId, roster.size(),
                support.userId(), support.userId());
        Long batchId = jdbc.queryForObject("SELECT id FROM grade_submit_batch WHERE batch_no=?",
                Long.class, batchNo);
        jdbc.update("UPDATE grade_record SET submit_batch_id=? WHERE class_id=? AND deleted=0 "
                + "AND status='SUBMITTED'", batchId, classId);
        return batchId;
    }

    public Map<String, Object> grade(Long recordId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT g.*,s.student_no studentNo,s.student_name studentName,co.course_code courseCode,"
                        + "co.course_name courseName,tc.class_code className,t.term_code termName "
                        + "FROM grade_record g LEFT JOIN base_student s ON s.id=g.student_id "
                        + "LEFT JOIN base_course co ON co.id=g.course_id "
                        + "LEFT JOIN teach_class tc ON tc.id=g.class_id "
                        + "LEFT JOIN base_term t ON t.id=g.term_id "
                        + "WHERE g.deleted=0 AND g.id=?", recordId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.GRADE_RECORD_NOT_FOUND);
        }
        return rows.get(0);
    }

    public List<Map<String, Object>> roster(Long classId) {
        return support.list(
                "SELECT es.student_id studentId,s.student_no studentNo,s.student_name studentName "
                        + "FROM enroll_selection es JOIN base_student s ON s.id=es.student_id "
                        + "WHERE es.deleted=0 AND es.class_id=? AND es.status='SELECTED' "
                        + "ORDER BY s.student_no", classId);
    }

    public Map<String, BigDecimal> componentsOf(Long classId, Long studentId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT component_type,score FROM grade_component_score WHERE deleted=0 "
                        + "AND class_id=? AND student_id=?", classId, studentId);
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            map.put(support.str(r.get("component_type")), support.decimal(r.get("score")));
        }
        return map;
    }

    /** 若成绩记录不存在则创建；供录入、提交、补考落库复用。 */
    public Long ensureRecord(Map<String, Object> cls, Long studentId) {
        Long classId = support.asLong(cls.get("class_id"), 0);
        List<Map<String, Object>> existing = support.list(
                "SELECT id FROM grade_record WHERE deleted=0 AND class_id=? AND student_id=? LIMIT 1",
                classId, studentId);
        if (!existing.isEmpty()) {
            return support.asLong(existing.get(0).get("id"), 0);
        }
        Long courseId = support.asLong(cls.get("course_id"), 0);
        Long termId = support.asLong(cls.get("term_id"), 0);
        String classType = support.str(cls.get("class_type"));
        int attempt = 1;
        if ("RETAKE".equals(classType)) {
            Integer max = jdbc.queryForObject("SELECT COALESCE(MAX(attempt_no),1) FROM grade_record "
                    + "WHERE deleted=0 AND student_id=? AND course_id=?", Integer.class, studentId, courseId);
            attempt = (max == null ? 1 : max) + 1;
        }
        BigDecimal credit = support.decimal(cls.get("course_credit"),
                support.decimal(cls.get("credit"), BigDecimal.ZERO));
        String scoreMode = support.str(cls.get("score_mode"));
        if (scoreMode.isBlank()) {
            scoreMode = "PERCENTAGE";
        }
        jdbc.update("INSERT INTO grade_record(student_id,class_id,course_id,term_id,credit,score_mode,"
                        + "record_type,attempt_no,status,is_pass,is_effective,version,create_by,update_by) "
                        + "VALUES(?,?,?,?,?,?,?,?,'DRAFT',0,0,0,?,?)",
                studentId, classId, courseId, termId, credit, scoreMode,
                "RETAKE".equals(classType) ? "RETAKE" : "NORMAL", attempt, support.userId(), support.userId());
        return jdbc.queryForObject("SELECT id FROM grade_record WHERE deleted=0 AND class_id=? "
                + "AND student_id=? ORDER BY id DESC LIMIT 1", Long.class, classId, studentId);
    }

    private BigDecimal componentFull(Long classId, String componentType) {
        for (Map<String, Object> c : configService.effectiveConfigs(classId)) {
            if (componentType.equals(String.valueOf(c.get("component_type")))) {
                return support.decimal(c.get("full_score"), new BigDecimal("100"));
            }
        }
        return new BigDecimal("100");
    }

    private void syncComponentColumn(Long gradeId, String type, BigDecimal score) {
        String col = switch (type) {
            case "USUAL" -> "usual_score";
            case "MIDTERM" -> "midterm_score";
            case "EXPERIMENT" -> "experiment_score";
            case "FINAL" -> "final_score";
            default -> null;
        };
        if (col != null) {
            jdbc.update("UPDATE grade_record SET " + col + "=?,update_by=? WHERE id=?", score, support.userId(), gradeId);
        }
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}