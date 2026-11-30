package com.fdzcxy.jwc.academic.teaching.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.entity.TeachClass;
import com.fdzcxy.jwc.academic.teaching.entity.TeachClassScope;
import com.fdzcxy.jwc.academic.teaching.entity.TeachClassTeacher;
import com.fdzcxy.jwc.academic.teaching.entity.TeachTextbook;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachClassMapper;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachClassScopeMapper;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachClassTeacherMapper;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachTextbookMapper;
import com.fdzcxy.jwc.academic.teaching.support.TeachingSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 教学班服务：开班、教师、授课范围、学生名单、教材、状态与复制。
 */
@Service
public class TeachingClassService {

    private final JdbcTemplate jdbc;
    private final TeachClassMapper classMapper;
    private final TeachClassTeacherMapper teacherMapper;
    private final TeachClassScopeMapper scopeMapper;
    private final TeachTextbookMapper textbookMapper;

    public TeachingClassService(JdbcTemplate jdbc, TeachClassMapper classMapper,
                                TeachClassTeacherMapper teacherMapper, TeachClassScopeMapper scopeMapper,
                                TeachTextbookMapper textbookMapper) {
        this.jdbc = jdbc;
        this.classMapper = classMapper;
        this.teacherMapper = teacherMapper;
        this.scopeMapper = scopeMapper;
        this.textbookMapper = textbookMapper;
    }

    public PageResult<Map<String, Object>> page(Long termId, Long deptId, String status, String keyword,
                                                Long courseId, Long teacherId, long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE c.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append(" AND c.term_id=? ");
            args.add(termId);
        }
        if (deptId != null) {
            where.append(" AND c.dept_id=? ");
            args.add(deptId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND c.status=? ");
            args.add(status);
        }
        if (courseId != null) {
            where.append(" AND c.course_id=? ");
            args.add(courseId);
        }
        if (teacherId != null) {
            where.append(" AND (c.main_teacher_id=? OR EXISTS (SELECT 1 FROM teach_class_teacher t WHERE t.class_id=c.id AND t.deleted=0 AND t.teacher_id=?)) ");
            args.add(teacherId);
            args.add(teacherId);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (c.class_code LIKE ? OR c.class_name LIKE ? OR co.course_name LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        String from = " FROM teach_class c LEFT JOIN base_course co ON co.id=c.course_id " +
                " LEFT JOIN base_term t ON t.id=c.term_id LEFT JOIN sys_dept d ON d.id=c.dept_id " +
                " LEFT JOIN base_teacher mt ON mt.id=c.main_teacher_id " + where;
        String countSql = "SELECT COUNT(*) " + from;
        String dataSql = "SELECT c.id, c.plan_id AS planId, c.class_code AS classCode, c.class_name AS className, " +
                " c.course_id AS courseId, co.course_code AS courseCode, co.course_name AS courseName, " +
                " c.term_id AS termId, t.term_code AS termCode, c.dept_id AS deptId, d.dept_name AS deptName, " +
                " c.class_type AS classType, c.credit, c.total_hours AS totalHours, c.capacity, " +
                " c.selected_count AS selectedCount, c.main_teacher_id AS mainTeacherId, mt.teacher_name AS mainTeacherName, " +
                " c.campus, c.status, c.version, c.remark, " +
                " (SELECT COUNT(*) FROM teach_schedule s WHERE s.deleted=0 AND s.status=1 AND s.class_id=c.id) AS scheduleCount " +
                from + " ORDER BY c.id DESC";
        return TeachingSupport.page(jdbc, countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT c.id, c.plan_id AS planId, c.class_code AS classCode, c.class_name AS className, " +
                        " c.course_id AS courseId, co.course_code AS courseCode, co.course_name AS courseName, " +
                        " c.term_id AS termId, t.term_code AS termCode, c.dept_id AS deptId, d.dept_name AS deptName, " +
                        " c.class_type AS classType, c.credit, c.total_hours AS totalHours, c.capacity, " +
                        " c.selected_count AS selectedCount, c.main_teacher_id AS mainTeacherId, mt.teacher_name AS mainTeacherName, " +
                        " c.campus, c.status, c.version, c.remark " +
                        "FROM teach_class c LEFT JOIN base_course co ON co.id=c.course_id " +
                        "LEFT JOIN base_term t ON t.id=c.term_id LEFT JOIN sys_dept d ON d.id=c.dept_id " +
                        "LEFT JOIN base_teacher mt ON mt.id=c.main_teacher_id WHERE c.id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.TEACH_CLASS_NOT_FOUND);
        }
        Map<String, Object> result = TeachingSupport.camel(rows.get(0));
        result.put("teachers", teachers(id));
        result.put("scopes", scopes(id));
        result.put("textbooks", textbooks(id));
        return result;
    }

    @Transactional
    public Long create(TeachingDtos.ClassSaveDTO dto) {
        validateCourseAndTerm(dto.getCourseId(), dto.getTermId());
        Map<String, Object> course = jdbc.queryForMap(
                "SELECT course_code AS courseCode, course_name AS courseName, credit, total_hours AS totalHours, dept_id AS deptId " +
                        "FROM base_course WHERE id=? AND deleted=0", dto.getCourseId());
        TeachClass c = new TeachClass();
        c.setPlanId(dto.getPlanId());
        c.setClassCode(dto.getClassCode() == null || dto.getClassCode().isBlank()
                ? "CL" + dto.getTermId() + "-" + dto.getCourseId() + "-" + System.currentTimeMillis() % 100000
                : dto.getClassCode().trim());
        c.setClassName(dto.getClassName() == null || dto.getClassName().isBlank()
                ? course.get("courseName") + "教学班" : dto.getClassName().trim());
        c.setCourseId(dto.getCourseId());
        c.setTermId(dto.getTermId());
        c.setDeptId(dto.getDeptId() == null ? TeachingSupport.asLong(course.get("deptId")) : dto.getDeptId());
        c.setClassType(dto.getClassType() == null ? "NORMAL" : dto.getClassType());
        c.setCredit(dto.getCredit() == null ? TeachingSupport.asDecimal(course.get("credit")) : dto.getCredit());
        c.setTotalHours(dto.getTotalHours() == null ? TeachingSupport.asInt(course.get("totalHours"), 0) : dto.getTotalHours());
        c.setCapacity(dto.getCapacity() == null ? 50 : dto.getCapacity());
        c.setSelectedCount(0);
        c.setMainTeacherId(dto.getMainTeacherId());
        c.setCampus(dto.getCampus());
        c.setStatus("OPEN");
        c.setVersion(0);
        c.setRemark(dto.getRemark());
        if (c.getCapacity() != null && c.getCapacity() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "容量必须大于 0");
        }
        if (c.getClassCode() != null) {
            Long dup = jdbc.queryForObject("SELECT COUNT(*) FROM teach_class WHERE deleted=0 AND class_code=?", Long.class, c.getClassCode());
            if (dup != null && dup > 0) {
                throw new BizException(ErrorCode.DUPLICATE);
            }
        }
        classMapper.insert(c);
        return c.getId();
    }

    @Transactional
    public void update(Long id, TeachingDtos.ClassSaveDTO dto) {
        TeachClass c = require(id);
        if (dto.getCapacity() != null && c.getSelectedCount() != null && dto.getCapacity() < c.getSelectedCount()) {
            throw new BizException(ErrorCode.CLASS_HAS_SELECTION);
        }
        if (dto.getCourseId() != null && !dto.getCourseId().equals(c.getCourseId()) && c.getSelectedCount() > 0) {
            throw new BizException(ErrorCode.CLASS_HAS_SELECTION);
        }
        if (dto.getCourseId() != null) {
            c.setCourseId(dto.getCourseId());
        }
        if (dto.getClassName() != null) {
            c.setClassName(dto.getClassName());
        }
        if (dto.getClassType() != null) {
            c.setClassType(dto.getClassType());
        }
        if (dto.getCredit() != null) {
            c.setCredit(dto.getCredit());
        }
        if (dto.getTotalHours() != null) {
            c.setTotalHours(dto.getTotalHours());
        }
        if (dto.getCapacity() != null) {
            c.setCapacity(dto.getCapacity());
        }
        if (dto.getMainTeacherId() != null) {
            c.setMainTeacherId(dto.getMainTeacherId());
        }
        if (dto.getDeptId() != null) {
            c.setDeptId(dto.getDeptId());
        }
        if (dto.getCampus() != null) {
            c.setCampus(dto.getCampus());
        }
        if (dto.getRemark() != null) {
            c.setRemark(dto.getRemark());
        }
        classMapper.updateById(c);
    }

    @Transactional
    public void delete(Long id) {
        TeachClass c = require(id);
        if (c.getSelectedCount() != null && c.getSelectedCount() > 0) {
            throw new BizException(ErrorCode.CLASS_HAS_SELECTION);
        }
        Long schedules = jdbc.queryForObject("SELECT COUNT(*) FROM teach_schedule WHERE deleted=0 AND class_id=?", Long.class, id);
        if (schedules != null && schedules > 0) {
            throw new BizException(ErrorCode.SCHEDULE_STATUS, "教学班已有排课，请先删除排课");
        }
        classMapper.deleteById(id);
    }

    @Transactional
    public void changeStatus(Long id, String status) {
        if (!List.of("OPEN", "CLOSED", "CANCELED").contains(status)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法教学班状态");
        }
        TeachClass c = require(id);
        if ("CANCELED".equals(status) && c.getSelectedCount() != null && c.getSelectedCount() > 0) {
            throw new BizException(ErrorCode.CLASS_HAS_SELECTION);
        }
        c.setStatus(status);
        classMapper.updateById(c);
    }

    public List<Map<String, Object>> teachers(Long classId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT t.id, t.teacher_id AS teacherId, b.teacher_no AS teacherNo, b.teacher_name AS teacherName, " +
                        " t.teacher_role AS teacherRole, t.teach_hours AS teachHours " +
                        "FROM teach_class_teacher t LEFT JOIN base_teacher b ON b.id=t.teacher_id " +
                        "WHERE t.deleted=0 AND t.class_id=? ORDER BY t.teacher_role, t.id", classId));
    }

    @Transactional
    public void assignTeachers(Long id, List<TeachingDtos.TeacherItemDTO> teachers) {
        TeachClass c = require(id);
        teacherMapper.delete(new LambdaQueryWrapper<TeachClassTeacher>().eq(TeachClassTeacher::getClassId, id));
        boolean hasMain = false;
        for (TeachingDtos.TeacherItemDTO item : teachers) {
            Long teacher = jdbc.queryForObject("SELECT COUNT(*) FROM base_teacher WHERE deleted=0 AND status=1 AND id=?",
                    Long.class, item.getTeacherId());
            if (teacher == null || teacher == 0) {
                throw new BizException(ErrorCode.TEACHER_NOT_FOUND);
            }
            Long allowed = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM base_teacher_course WHERE deleted=0 AND teacher_id=? AND course_id=?",
                    Long.class, item.getTeacherId(), c.getCourseId());
            if (allowed == null || allowed == 0) {
                throw new BizException(ErrorCode.TEACHER_COURSE_NOT_ALLOWED);
            }
            TeachClassTeacher relation = new TeachClassTeacher();
            relation.setClassId(id);
            relation.setTeacherId(item.getTeacherId());
            relation.setTeacherRole(item.getTeacherRole() == null ? "MAIN" : item.getTeacherRole());
            relation.setTeachHours(item.getTeachHours() == null ? 0 : item.getTeachHours());
            teacherMapper.insert(relation);
            if ("MAIN".equals(relation.getTeacherRole())) {
                hasMain = true;
                c.setMainTeacherId(item.getTeacherId());
            }
        }
        if (!hasMain) {
            c.setMainTeacherId(null);
        }
        classMapper.updateById(c);
    }

    public List<Map<String, Object>> scopes(Long classId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT id, class_id AS classId, scope_type AS scopeType, ref_id AS refId, is_required AS isRequired " +
                        "FROM teach_class_scope WHERE deleted=0 AND class_id=? ORDER BY id", classId));
    }

    @Transactional
    public void assignScopes(Long id, List<TeachingDtos.ScopeItemDTO> scopes) {
        require(id);
        scopeMapper.delete(new LambdaQueryWrapper<TeachClassScope>().eq(TeachClassScope::getClassId, id));
        for (TeachingDtos.ScopeItemDTO item : scopes) {
            if (!List.of("CLASS", "MAJOR", "DIRECTION", "GRADE", "STUDENT").contains(item.getScopeType())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "非法授课范围类型");
            }
            TeachClassScope scope = new TeachClassScope();
            scope.setClassId(id);
            scope.setScopeType(item.getScopeType());
            scope.setRefId(item.getRefId());
            scope.setIsRequired(item.getIsRequired() == null ? 1 : item.getIsRequired());
            scopeMapper.insert(scope);
        }
    }

    public List<Map<String, Object>> students(Long classId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT s.id, s.student_no AS studentNo, s.student_name AS studentName, s.gender, " +
                        " m.major_name AS majorName, c.class_name AS adminClassName, e.status " +
                        "FROM enroll_selection e JOIN base_student s ON s.id=e.student_id " +
                        "LEFT JOIN base_major m ON m.id=s.major_id LEFT JOIN base_class c ON c.id=s.class_id " +
                        "WHERE e.deleted=0 AND e.class_id=? AND e.status IN ('SELECTED','SUBMITTED','WAITLIST') " +
                        "ORDER BY s.student_no", classId));
    }

    public List<Map<String, Object>> textbooks(Long classId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT t.id, t.textbook_id AS textbookId, b.title AS textbookName, b.isbn, b.author, " +
                        " b.publisher, b.price, t.order_required AS orderRequired, t.discount_price AS discountPrice, t.remark " +
                        "FROM teach_textbook t LEFT JOIN base_textbook b ON b.id=t.textbook_id " +
                        "WHERE t.deleted=0 AND t.class_id=? ORDER BY t.id", classId));
    }

    @Transactional
    public void assignTextbooks(Long id, List<TeachingDtos.TextbookItemDTO> textbooks) {
        require(id);
        textbookMapper.delete(new LambdaQueryWrapper<TeachTextbook>().eq(TeachTextbook::getClassId, id));
        if (textbooks == null) {
            return;
        }
        for (TeachingDtos.TextbookItemDTO item : textbooks) {
            TeachTextbook relation = new TeachTextbook();
            relation.setClassId(id);
            relation.setTextbookId(item.getTextbookId());
            relation.setOrderRequired(item.getOrderRequired() == null ? 1 : item.getOrderRequired());
            relation.setDiscountPrice(item.getDiscountPrice());
            relation.setRemark(item.getRemark());
            textbookMapper.insert(relation);
        }
    }

    @SuppressWarnings("unchecked")
    @Transactional
    public int batch(List<TeachingDtos.ClassSaveDTO> classes) {
        int count = 0;
        for (TeachingDtos.ClassSaveDTO dto : classes) {
            create(dto);
            count++;
        }
        return count;
    }

    /** 复制教学班：只复制班级、教师、范围和教材，不带学生与排课。 */
    @Transactional
    public Long copy(Long id) {
        TeachClass source = require(id);
        TeachClass target = new TeachClass();
        target.setPlanId(source.getPlanId());
        target.setClassCode(source.getClassCode() + "-C" + System.currentTimeMillis() % 100000);
        target.setClassName(source.getClassName() + "（复制）");
        target.setCourseId(source.getCourseId());
        target.setTermId(source.getTermId());
        target.setDeptId(source.getDeptId());
        target.setClassType(source.getClassType());
        target.setCredit(source.getCredit());
        target.setTotalHours(source.getTotalHours());
        target.setCapacity(source.getCapacity());
        target.setSelectedCount(0);
        target.setMainTeacherId(source.getMainTeacherId());
        target.setCampus(source.getCampus());
        target.setStatus("OPEN");
        target.setVersion(0);
        classMapper.insert(target);
        for (Map<String, Object> t : jdbc.queryForList(
                "SELECT teacher_id, teacher_role, teach_hours FROM teach_class_teacher WHERE deleted=0 AND class_id=?", id)) {
            TeachClassTeacher relation = new TeachClassTeacher();
            relation.setClassId(target.getId());
            relation.setTeacherId(TeachingSupport.asLong(t.get("teacher_id")));
            relation.setTeacherRole(TeachingSupport.asString(t.get("teacher_role")));
            relation.setTeachHours(TeachingSupport.asInt(t.get("teach_hours"), 0));
            teacherMapper.insert(relation);
        }
        for (Map<String, Object> s : jdbc.queryForList(
                "SELECT scope_type, ref_id, is_required FROM teach_class_scope WHERE deleted=0 AND class_id=?", id)) {
            TeachClassScope scope = new TeachClassScope();
            scope.setClassId(target.getId());
            scope.setScopeType(TeachingSupport.asString(s.get("scope_type")));
            scope.setRefId(TeachingSupport.asLong(s.get("ref_id")));
            scope.setIsRequired(TeachingSupport.asInt(s.get("is_required"), 1));
            scopeMapper.insert(scope);
        }
        return target.getId();
    }

    public List<Map<String, Object>> options(Long termId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT c.id, CONCAT(c.class_code, ' / ', co.course_name, ' / ', c.class_name) AS name, " +
                        " c.course_id AS courseId, c.term_id AS termId " +
                        "FROM teach_class c LEFT JOIN base_course co ON co.id=c.course_id " +
                        "WHERE c.deleted=0 AND c.status='OPEN' AND (? IS NULL OR c.term_id=?) ORDER BY c.class_code",
                termId, termId));
    }

    public List<Map<String, Object>> myClasses(Long teacherId, Long termId) {
        return TeachingSupport.camel(jdbc.queryForList(
                "SELECT DISTINCT c.id, c.class_code AS classCode, c.class_name AS className, co.course_name AS courseName, " +
                        " co.course_code AS courseCode, c.credit, c.total_hours AS totalHours, c.capacity, " +
                        " c.selected_count AS selectedCount, c.status, t.teacher_role AS teacherRole, " +
                        " t.teach_hours AS teachHours " +
                        "FROM teach_class c JOIN teach_class_teacher t ON t.class_id=c.id AND t.deleted=0 " +
                        "LEFT JOIN base_course co ON co.id=c.course_id " +
                        "WHERE c.deleted=0 AND t.teacher_id=? AND (? IS NULL OR c.term_id=?) ORDER BY c.class_code",
                teacherId, termId, termId));
    }

    private TeachClass require(Long id) {
        TeachClass c = classMapper.selectById(id);
        if (c == null || Integer.valueOf(1).equals(c.getDeleted())) {
            throw new BizException(ErrorCode.TEACH_CLASS_NOT_FOUND);
        }
        return c;
    }

    private void validateCourseAndTerm(Long courseId, Long termId) {
        Long course = jdbc.queryForObject("SELECT COUNT(*) FROM base_course WHERE deleted=0 AND status=1 AND id=?", Long.class, courseId);
        if (course == null || course == 0) {
            throw new BizException(ErrorCode.COURSE_NOT_FOUND);
        }
        Long term = jdbc.queryForObject("SELECT COUNT(*) FROM base_term WHERE deleted=0 AND status=1 AND id=?", Long.class, termId);
        if (term == null || term == 0) {
            throw new BizException(ErrorCode.TERM_NOT_FOUND);
        }
    }
}