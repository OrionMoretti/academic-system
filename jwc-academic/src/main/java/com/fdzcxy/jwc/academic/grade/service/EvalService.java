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
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 评教：任务、题目、覆盖教学班、学生提交、结果聚合。
 */
@Service
@RequiredArgsConstructor
public class EvalService {

    private final JdbcTemplate jdbc;
    private final GradeSupport support;

    public PageResult<Map<String, Object>> tasks(String status, Long termId, long pageNum, long pageSize) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM eval_task t LEFT JOIN base_term bt ON bt.id=t.term_id "
                + "WHERE t.deleted=0 ");
        if (status != null && !status.isBlank()) {
            where.append("AND t.status=? ");
            args.add(status);
        }
        if (termId != null) {
            where.append("AND t.term_id=? ");
            args.add(termId);
        }
        String countSql = "SELECT COUNT(*)" + where;
        String dataSql = "SELECT t.id,t.term_id termId,bt.term_code termName,t.task_type taskType,t.title,"
                + "t.start_time startTime,t.end_time endTime,t.status,t.anonymous,t.description,"
                + "(SELECT COUNT(*) FROM eval_task_class c WHERE c.deleted=0 AND c.task_id=t.id) classCount,"
                + "(SELECT COUNT(*) FROM eval_record r WHERE r.deleted=0 AND r.task_id=t.id) recordCount " + where
                + "ORDER BY t.id DESC";
        return support.page(countSql, dataSql, args, pageNum, pageSize);
    }

    @Transactional
    public Long create(GradeDtos.EvalTaskSaveDTO dto) {
        validateTask(dto);
        jdbc.update("INSERT INTO eval_task(term_id,task_type,title,start_time,end_time,status,anonymous,"
                        + "description,create_by,update_by) VALUES(?,?,?,?,?,'DRAFT',?,?,?,?)",
                dto.getTermId() == null ? support.currentTermId() : dto.getTermId(),
                dto.getTaskType() == null ? "MIDTERM" : dto.getTaskType(), dto.getTitle(),
                dto.getStartTime(), dto.getEndTime(), dto.getAnonymous() == null ? 1 : dto.getAnonymous(),
                dto.getDescription(), support.userId(), support.userId());
        return jdbc.queryForObject("SELECT id FROM eval_task WHERE deleted=0 ORDER BY id DESC LIMIT 1", Long.class);
    }

    @Transactional
    public void update(Long id, GradeDtos.EvalTaskSaveDTO dto) {
        Map<String, Object> task = task(id);
        if (!"DRAFT".equals(String.valueOf(task.get("status")))) {
            throw new BizException(ErrorCode.GRADE_STATUS_INVALID, "只有草稿任务可以修改");
        }
        validateTask(dto);
        jdbc.update("UPDATE eval_task SET term_id=?,task_type=?,title=?,start_time=?,end_time=?,"
                        + "anonymous=?,description=?,update_by=? WHERE id=?",
                dto.getTermId() == null ? task.get("term_id") : dto.getTermId(),
                dto.getTaskType() == null ? task.get("task_type") : dto.getTaskType(), dto.getTitle(),
                dto.getStartTime(), dto.getEndTime(), dto.getAnonymous(), dto.getDescription(),
                support.userId(), id);
    }

    @Transactional
    public void delete(Long id) {
        Map<String, Object> task = task(id);
        if (!"DRAFT".equals(String.valueOf(task.get("status")))) {
            throw new BizException(ErrorCode.GRADE_STATUS_INVALID, "只有草稿任务可以删除");
        }
        jdbc.update("UPDATE eval_task SET deleted=1,update_by=? WHERE id=?", support.userId(), id);
    }

    @Transactional
    public void publish(Long id) {
        task(id);
        Integer q = jdbc.queryForObject("SELECT COUNT(*) FROM eval_question WHERE deleted=0 AND task_id=?",
                Integer.class, id);
        Integer c = jdbc.queryForObject("SELECT COUNT(*) FROM eval_task_class WHERE deleted=0 AND task_id=?",
                Integer.class, id);
        if (q == null || q == 0) {
            throw new BizException(ErrorCode.EVAL_QUESTION_REQUIRED, "评教任务未配置题目");
        }
        if (c == null || c == 0) {
            throw new BizException(ErrorCode.EVAL_SCOPE, "评教任务未设置覆盖教学班");
        }
        int updated = jdbc.update("UPDATE eval_task SET status=IF(NOW() BETWEEN start_time AND end_time,"
                + "'RUNNING','PUBLISHED'),update_by=? WHERE id=? AND status='DRAFT'", support.userId(), id);
        if (updated == 0) {
            throw new BizException(ErrorCode.GRADE_STATUS_INVALID, "任务不是草稿状态");
        }
    }

    @Transactional
    public void close(Long id) {
        task(id);
        jdbc.update("UPDATE eval_task SET status='CLOSED',update_by=? WHERE id=?", support.userId(), id);
    }

    public List<Map<String, Object>> classes(Long taskId) {
        task(taskId);
        return support.list(
                "SELECT c.id,c.class_id classId,tc.class_code classCode,co.course_name courseName,"
                        + "c.teacher_id teacherId,bt.teacher_name teacherName,c.status "
                        + "FROM eval_task_class c LEFT JOIN teach_class tc ON tc.id=c.class_id "
                        + "LEFT JOIN base_course co ON co.id=tc.course_id "
                        + "LEFT JOIN base_teacher bt ON bt.id=c.teacher_id "
                        + "WHERE c.deleted=0 AND c.task_id=? ORDER BY c.id", taskId);
    }

    @Transactional
    public void saveClasses(Long taskId, GradeDtos.EvalClassSaveDTO dto) {
        task(taskId);
        jdbc.update("UPDATE eval_task_class SET deleted=1,update_by=? WHERE task_id=? AND deleted=0",
                support.userId(), taskId);
        if (dto.getClassIds() == null) {
            return;
        }
        for (Long classId : dto.getClassIds()) {
            Map<String, Object> cls = support.classInfo(classId);
            jdbc.update("INSERT INTO eval_task_class(task_id,class_id,teacher_id,status,create_by,update_by) "
                            + "VALUES(?,?,?,'PENDING',?,?)",
                    taskId, classId, cls.get("main_teacher_id"), support.userId(), support.userId());
        }
    }

    public List<Map<String, Object>> questions(Long taskId) {
        task(taskId);
        return support.list(
                "SELECT id,question_no questionNo,question_text questionText,question_type questionType,"
                        + "max_score maxScore,sort_no sortNo,required FROM eval_question "
                        + "WHERE deleted=0 AND task_id=? ORDER BY sort_no,question_no", taskId);
    }

    @Transactional
    public void saveQuestions(Long taskId, GradeDtos.EvalQuestionSaveDTO dto) {
        task(taskId);
        if (dto.getQuestions() == null || dto.getQuestions().isEmpty()) {
            throw new BizException(ErrorCode.EVAL_QUESTION_REQUIRED);
        }
        jdbc.update("UPDATE eval_question SET deleted=1,update_by=? WHERE task_id=? AND deleted=0",
                support.userId(), taskId);
        int no = 1;
        for (GradeDtos.Question q : dto.getQuestions()) {
            if (q.getQuestionText() == null || q.getQuestionText().isBlank()) {
                throw new BizException(ErrorCode.EVAL_QUESTION_REQUIRED, "评教题目内容不能为空");
            }
            jdbc.update("INSERT INTO eval_question(task_id,question_no,question_text,question_type,max_score,"
                            + "sort_no,required,create_by,update_by) VALUES(?,?,?,?,?,?,?,?,?)",
                    taskId, q.getQuestionNo() == null ? no : q.getQuestionNo(), q.getQuestionText(),
                    q.getQuestionType() == null ? "RATING" : q.getQuestionType(),
                    q.getMaxScore() == null ? new BigDecimal("5") : q.getMaxScore(),
                    q.getSortNo() == null ? no : q.getSortNo(),
                    q.getRequired() == null ? 1 : q.getRequired(), support.userId(), support.userId());
            no++;
        }
    }

    public List<Map<String, Object>> myTasks() {
        Long studentId = support.studentId();
        return support.list(
                "SELECT c.id taskClassId,t.id taskId,t.title,t.task_type taskType,t.start_time startTime,"
                        + "t.end_time endTime,t.anonymous,tc.class_code classCode,co.course_name courseName,"
                        + "bt.teacher_name teacherName,c.status,"
                        + "(SELECT COUNT(*) FROM eval_record r WHERE r.deleted=0 AND r.task_class_id=c.id "
                        + "AND r.student_id=? AND r.status='SUBMITTED') submitted "
                        + "FROM eval_task t JOIN eval_task_class c ON c.task_id=t.id AND c.deleted=0 "
                        + "JOIN teach_class tc ON tc.id=c.class_id LEFT JOIN base_course co ON co.id=tc.course_id "
                        + "LEFT JOIN base_teacher bt ON bt.id=c.teacher_id "
                        + "JOIN enroll_selection es ON es.class_id=c.class_id AND es.deleted=0 "
                        + "AND es.student_id=? AND es.status='SELECTED' "
                        + "WHERE t.deleted=0 AND t.status IN('PUBLISHED','RUNNING') "
                        + "ORDER BY t.end_time,c.id", studentId, studentId);
    }

    public Map<String, Object> form(Long taskClassId) {
        Long studentId = support.studentId();
        Map<String, Object> tc = taskClass(taskClassId);
        if (!studentInClass(studentId, support.asLong(tc.get("class_id"), 0))) {
            throw new BizException(ErrorCode.EVAL_SCOPE);
        }
        Map<String, Object> task = task(support.asLong(tc.get("task_id"), 0));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskClass", tc);
        result.put("task", task);
        result.put("questions", questions(support.asLong(task.get("id"), 0)));
        List<Map<String, Object>> records = support.list(
                "SELECT id,total_score totalScore,comment,submit_time submitTime,status FROM eval_record "
                        + "WHERE deleted=0 AND task_class_id=? AND student_id=?", taskClassId, studentId);
        result.put("myRecord", records.isEmpty() ? null : records.get(0));
        return result;
    }

    @Transactional
    public void submit(Long taskClassId, GradeDtos.EvalSubmitDTO dto) {
        Long studentId = support.studentId();
        Map<String, Object> tc = taskClass(taskClassId);
        Map<String, Object> task = task(support.asLong(tc.get("task_id"), 0));
        if (!"RUNNING".equals(String.valueOf(task.get("status")))
                && !"PUBLISHED".equals(String.valueOf(task.get("status")))) {
            throw new BizException(ErrorCode.EVAL_WINDOW, "评教任务未开放");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(support.dateTime(task.get("start_time")))
                || now.isAfter(support.dateTime(task.get("end_time")))) {
            throw new BizException(ErrorCode.EVAL_WINDOW);
        }
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM eval_record WHERE deleted=0 AND "
                + "task_class_id=? AND student_id=? AND status='SUBMITTED'", Long.class, taskClassId, studentId);
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.EVAL_DUPLICATE);
        }
        if (dto.getAnswers() == null || dto.getAnswers().isEmpty()) {
            throw new BizException(ErrorCode.EVAL_QUESTION_REQUIRED);
        }
        BigDecimal total = BigDecimal.ZERO;
        jdbc.update("INSERT INTO eval_record(task_id,task_class_id,student_id,teacher_id,total_score,comment,"
                        + "anonymous,submit_time,status,create_by,update_by) VALUES(?,?,?,?,?,?,?,NOW(),"
                        + "'SUBMITTED',?,?)",
                task.get("id"), taskClassId, studentId, tc.get("teacher_id"), total, dto.getComment(),
                support.asInt(task.get("anonymous"), 1), support.userId(), support.userId());
        Long recordId = jdbc.queryForObject("SELECT id FROM eval_record WHERE deleted=0 AND task_class_id=? "
                + "AND student_id=? ORDER BY id DESC LIMIT 1", Long.class, taskClassId, studentId);
        for (GradeDtos.Answer a : dto.getAnswers()) {
            if (a.getQuestionId() == null) {
                continue;
            }
            List<Map<String, Object>> qs = support.list(
                    "SELECT max_score,required FROM eval_question WHERE deleted=0 AND id=? AND task_id=?",
                    a.getQuestionId(), task.get("id"));
            if (qs.isEmpty()) {
                throw new BizException(ErrorCode.EVAL_QUESTION_REQUIRED);
            }
            BigDecimal max = support.decimal(qs.get(0).get("max_score"), new BigDecimal("5"));
            if (support.asInt(qs.get(0).get("required"), 1) == 1 && a.getScore() == null) {
                throw new BizException(ErrorCode.EVAL_QUESTION_REQUIRED, "必答题未评分");
            }
            if (a.getScore() != null && (a.getScore().compareTo(BigDecimal.ZERO) < 0
                    || a.getScore().compareTo(max) > 0)) {
                throw new BizException(ErrorCode.EVAL_QUESTION_REQUIRED, "评分超出范围");
            }
            jdbc.update("INSERT INTO eval_answer(record_id,question_id,score,answer_text,create_by,update_by) "
                            + "VALUES(?,?,?,?,?,?)",
                    recordId, a.getQuestionId(), a.getScore(), a.getAnswerText(),
                    support.userId(), support.userId());
            if (a.getScore() != null) {
                total = total.add(a.getScore());
            }
        }
        jdbc.update("UPDATE eval_record SET total_score=? WHERE id=?", total, recordId);
        jdbc.update("UPDATE eval_task_class SET status='EVALUATED' WHERE id=? AND deleted=0", taskClassId);
    }

    public Map<String, Object> results(Long taskId, Long classId) {
        Map<String, Object> task = taskId == null ? null : task(taskId);
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM eval_task_class c "
                + "LEFT JOIN eval_record r ON r.task_class_id=c.id AND r.deleted=0 AND r.status='SUBMITTED' "
                + "LEFT JOIN teach_class tc ON tc.id=c.class_id LEFT JOIN base_course co ON co.id=tc.course_id "
                + "LEFT JOIN base_teacher bt ON bt.id=c.teacher_id WHERE c.deleted=0 ");
        if (taskId != null) {
            where.append("AND c.task_id=? ");
            args.add(taskId);
        }
        if (classId != null) {
            where.append("AND c.class_id=? ");
            args.add(classId);
        }
        if (support.isTeacher() && !support.isAdmin()) {
            where.append("AND c.teacher_id=? ");
            args.add(support.teacherId());
        }
        where.append("GROUP BY c.id,c.class_id,tc.class_code,co.course_name,c.teacher_id,bt.teacher_name ");
        List<Map<String, Object>> rows = support.list(
                "SELECT c.id taskClassId,c.task_id taskId,c.class_id classId,tc.class_code classCode,"
                        + "co.course_name courseName,c.teacher_id teacherId,bt.teacher_name teacherName,"
                        + "COUNT(r.id) recordCount,COALESCE(AVG(r.total_score),0) avgScore,"
                        + "(SELECT COUNT(*) FROM enroll_selection es WHERE es.deleted=0 AND es.class_id=c.class_id "
                        + "AND es.status='SELECTED') studentCount " + where + "ORDER BY avgScore DESC",
                args.toArray());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("task", task);
        result.put("items", rows);
        return result;
    }

    public List<Map<String, Object>> teachingAward(Long taskId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT c.teacher_id teacherId,bt.teacher_name teacherName,COUNT(r.id) recordCount,"
                        + "ROUND(AVG(r.total_score),2) avgScore "
                        + "FROM eval_task_class c JOIN eval_record r ON r.task_class_id=c.id AND r.deleted=0 "
                        + "AND r.status='SUBMITTED' LEFT JOIN base_teacher bt ON bt.id=c.teacher_id "
                        + "WHERE c.deleted=0 AND c.task_id=? GROUP BY c.teacher_id,bt.teacher_name "
                        + "ORDER BY avgScore DESC,recordCount DESC", taskId);
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).put("rank", i + 1);
        }
        return rows;
    }

    public List<Map<String, Object>> exportResults(Long taskId) {
        task(taskId);
        return support.list(
                "SELECT tc.class_code classCode,co.course_name courseName,bt.teacher_name teacherName,"
                        + "COUNT(r.id) recordCount,ROUND(AVG(r.total_score),2) avgScore "
                        + "FROM eval_task_class c LEFT JOIN eval_record r ON r.task_class_id=c.id "
                        + "AND r.deleted=0 AND r.status='SUBMITTED' LEFT JOIN teach_class tc ON tc.id=c.class_id "
                        + "LEFT JOIN base_course co ON co.id=tc.course_id LEFT JOIN base_teacher bt ON bt.id=c.teacher_id "
                        + "WHERE c.deleted=0 AND c.task_id=? GROUP BY c.id,tc.class_code,co.course_name,bt.teacher_name "
                        + "ORDER BY tc.class_code", taskId);
    }

    private void validateTask(GradeDtos.EvalTaskSaveDTO dto) {
        if (dto.getTitle() == null || dto.getTitle().isBlank()
                || dto.getStartTime() == null || dto.getEndTime() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "评教任务标题与起止时间不能为空");
        }
        if (dto.getStartTime().compareTo(dto.getEndTime()) >= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "评教开始时间必须早于结束时间");
        }
    }

    private boolean studentInClass(Long studentId, Long classId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM enroll_selection WHERE deleted=0 "
                + "AND class_id=? AND student_id=? AND status='SELECTED'", Integer.class, classId, studentId);
        return n != null && n > 0;
    }

    private Map<String, Object> taskClass(Long id) {
        List<Map<String, Object>> rows = support.list(
                "SELECT c.*,tc.class_code classCode,co.course_name courseName,bt.teacher_name teacherName "
                        + "FROM eval_task_class c LEFT JOIN teach_class tc ON tc.id=c.class_id "
                        + "LEFT JOIN base_course co ON co.id=tc.course_id "
                        + "LEFT JOIN base_teacher bt ON bt.id=c.teacher_id "
                        + "WHERE c.deleted=0 AND c.id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.EVAL_TASK_CLASS_NOT_FOUND);
        }
        return rows.get(0);
    }

    private Map<String, Object> task(Long id) {
        List<Map<String, Object>> rows = support.list(
                "SELECT * FROM eval_task WHERE deleted=0 AND id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.EVAL_TASK_NOT_FOUND);
        }
        return rows.get(0);
    }
}
