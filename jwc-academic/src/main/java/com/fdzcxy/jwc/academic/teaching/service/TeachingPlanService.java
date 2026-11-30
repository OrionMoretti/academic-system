package com.fdzcxy.jwc.academic.teaching.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.entity.TeachClass;
import com.fdzcxy.jwc.academic.teaching.entity.TeachCoursePlan;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachClassMapper;
import com.fdzcxy.jwc.academic.teaching.mapper.TeachCoursePlanMapper;
import com.fdzcxy.jwc.academic.teaching.support.TeachingSupport;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 开课计划服务。
 *
 * <p>状态机：DRAFT → SUBMITTED → APPROVED；DRAFT/SUBMITTED 可取消为 CANCELED；
 * 审核驳回回到 DRAFT。只有 APPROVED 计划可以生成教学班。</p>
 */
@Service
public class TeachingPlanService {

    private final JdbcTemplate jdbc;
    private final TeachCoursePlanMapper planMapper;
    private final TeachClassMapper classMapper;

    public TeachingPlanService(JdbcTemplate jdbc, TeachCoursePlanMapper planMapper, TeachClassMapper classMapper) {
        this.jdbc = jdbc;
        this.planMapper = planMapper;
        this.classMapper = classMapper;
    }

    public PageResult<Map<String, Object>> page(Long termId, Long deptId, String status, String keyword,
                                                long pageNum, long pageSize) {
        StringBuilder where = new StringBuilder(" WHERE p.deleted=0 ");
        List<Object> args = new ArrayList<>();
        if (termId != null) {
            where.append(" AND p.term_id=? ");
            args.add(termId);
        }
        if (deptId != null) {
            where.append(" AND p.dept_id=? ");
            args.add(deptId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND p.status=? ");
            args.add(status);
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (p.plan_code LIKE ? OR c.course_name LIKE ? OR c.course_code LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        String from = " FROM teach_course_plan p " +
                " LEFT JOIN base_course c ON c.id=p.course_id " +
                " LEFT JOIN sys_dept d ON d.id=p.dept_id " +
                " LEFT JOIN base_term t ON t.id=p.term_id " + where;
        String countSql = "SELECT COUNT(*) " + from;
        String dataSql = "SELECT p.id, p.plan_code AS planCode, p.term_id AS termId, t.term_code AS termCode, " +
                " p.course_id AS courseId, c.course_code AS courseCode, c.course_name AS courseName, " +
                " c.credit, c.total_hours AS totalHours, p.dept_id AS deptId, d.dept_name AS deptName, " +
                " p.program_id AS programId, p.grade_year AS gradeYear, p.major_id AS majorId, " +
                " p.direction_id AS directionId, p.expected_class_count AS expectedClassCount, " +
                " p.expected_students AS expectedStudents, p.status, p.remark, p.submit_time AS submitTime, " +
                " p.approve_time AS approveTime, p.create_time AS createTime " + from + " ORDER BY p.id DESC";
        return TeachingSupport.page(jdbc, countSql, dataSql, args, pageNum, pageSize);
    }

    public Map<String, Object> detail(Long id) {
        TeachCoursePlan plan = planMapper.selectById(id);
        if (plan == null || Integer.valueOf(1).equals(plan.getDeleted())) {
            throw new BizException(ErrorCode.COURSE_PLAN_NOT_FOUND);
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT p.id, p.plan_code AS planCode, p.term_id AS termId, t.term_code AS termCode, " +
                        " p.course_id AS courseId, c.course_code AS courseCode, c.course_name AS courseName, " +
                        " c.credit, c.total_hours AS totalHours, c.assess_type AS assessType, " +
                        " p.dept_id AS deptId, d.dept_name AS deptName, p.program_id AS programId, " +
                        " p.grade_year AS gradeYear, p.major_id AS majorId, p.direction_id AS directionId, " +
                        " p.expected_class_count AS expectedClassCount, p.expected_students AS expectedStudents, " +
                        " p.status, p.remark, p.submit_by AS submitBy, p.submit_time AS submitTime, " +
                        " p.approve_by AS approveBy, p.approve_time AS approveTime, p.create_time AS createTime " +
                        "FROM teach_course_plan p LEFT JOIN base_course c ON c.id=p.course_id " +
                        "LEFT JOIN sys_dept d ON d.id=p.dept_id LEFT JOIN base_term t ON t.id=p.term_id " +
                        "WHERE p.id=?", id);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.COURSE_PLAN_NOT_FOUND);
        }
        Map<String, Object> result = TeachingSupport.camel(rows.get(0));
        List<Map<String, Object>> classes = jdbc.queryForList(
                "SELECT id, class_code AS classCode, class_name AS className, status, capacity, selected_count AS selectedCount " +
                        "FROM teach_class WHERE deleted=0 AND plan_id=? ORDER BY id", id);
        result.put("classes", TeachingSupport.camel(classes));
        return result;
    }

    @Transactional
    public Long create(TeachingDtos.PlanSaveDTO dto) {
        validateRefs(dto.getTermId(), dto.getCourseId(), dto.getDeptId());
        Long exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM teach_course_plan WHERE deleted=0 AND term_id=? AND course_id=? AND dept_id=?",
                Long.class, dto.getTermId(), dto.getCourseId(), dto.getDeptId());
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "该学期、课程、开课院系已存在开课计划");
        }
        TeachCoursePlan plan = new TeachCoursePlan();
        plan.setPlanCode("CP" + dto.getTermId() + "-" + dto.getCourseId() + "-" + System.currentTimeMillis() % 100000);
        plan.setTermId(dto.getTermId());
        plan.setCourseId(dto.getCourseId());
        plan.setDeptId(dto.getDeptId());
        plan.setProgramId(dto.getProgramId());
        plan.setGradeYear(dto.getGradeYear());
        plan.setMajorId(dto.getMajorId());
        plan.setDirectionId(dto.getDirectionId());
        plan.setExpectedClassCount(dto.getExpectedClassCount() == null ? 1 : dto.getExpectedClassCount());
        plan.setExpectedStudents(dto.getExpectedStudents() == null ? 0 : dto.getExpectedStudents());
        plan.setStatus("DRAFT");
        plan.setRemark(dto.getRemark());
        planMapper.insert(plan);
        return plan.getId();
    }

    @Transactional
    public void update(Long id, TeachingDtos.PlanSaveDTO dto) {
        TeachCoursePlan plan = requireDraft(id);
        validateRefs(dto.getTermId(), dto.getCourseId(), dto.getDeptId());
        plan.setTermId(dto.getTermId());
        plan.setCourseId(dto.getCourseId());
        plan.setDeptId(dto.getDeptId());
        plan.setProgramId(dto.getProgramId());
        plan.setGradeYear(dto.getGradeYear());
        plan.setMajorId(dto.getMajorId());
        plan.setDirectionId(dto.getDirectionId());
        plan.setExpectedClassCount(dto.getExpectedClassCount());
        plan.setExpectedStudents(dto.getExpectedStudents());
        plan.setRemark(dto.getRemark());
        planMapper.updateById(plan);
    }

    @Transactional
    public void delete(Long id) {
        requireDraft(id);
        Long classes = jdbc.queryForObject("SELECT COUNT(*) FROM teach_class WHERE deleted=0 AND plan_id=?", Long.class, id);
        if (classes != null && classes > 0) {
            throw new BizException(ErrorCode.PLAN_HAS_CLASS);
        }
        planMapper.deleteById(id);
    }

    @Transactional
    public void submit(Long id) {
        TeachCoursePlan plan = requireDraft(id);
        validateRefs(plan.getTermId(), plan.getCourseId(), plan.getDeptId());
        plan.setStatus("SUBMITTED");
        plan.setSubmitBy(SecurityUtils.getUserId());
        plan.setSubmitTime(LocalDateTime.now());
        planMapper.updateById(plan);
    }

    @Transactional
    public void approve(Long id) {
        TeachCoursePlan plan = requireStatus(id, "SUBMITTED");
        plan.setStatus("APPROVED");
        plan.setApproveBy(SecurityUtils.getUserId());
        plan.setApproveTime(LocalDateTime.now());
        planMapper.updateById(plan);
    }

    @Transactional
    public void reject(Long id, String reason) {
        TeachCoursePlan plan = requireStatus(id, "SUBMITTED");
        plan.setStatus("DRAFT");
        plan.setApproveBy(SecurityUtils.getUserId());
        plan.setApproveTime(LocalDateTime.now());
        plan.setRemark(appendRemark(plan.getRemark(), "驳回原因：" + (reason == null ? "" : reason)));
        planMapper.updateById(plan);
    }

    @Transactional
    public void cancel(Long id) {
        TeachCoursePlan plan = planMapper.selectById(id);
        if (plan == null) {
            throw new BizException(ErrorCode.COURSE_PLAN_NOT_FOUND);
        }
        if (!"DRAFT".equals(plan.getStatus()) && !"SUBMITTED".equals(plan.getStatus())) {
            throw new BizException(ErrorCode.PLAN_STATUS, "当前状态不能取消");
        }
        Long classes = jdbc.queryForObject("SELECT COUNT(*) FROM teach_class WHERE deleted=0 AND plan_id=?", Long.class, id);
        if (classes != null && classes > 0) {
            throw new BizException(ErrorCode.PLAN_HAS_CLASS);
        }
        plan.setStatus("CANCELED");
        planMapper.updateById(plan);
    }

    @Transactional
    public int copy(TeachingDtos.PlanCopyDTO dto) {
        List<Map<String, Object>> plans = jdbc.queryForList(
                "SELECT * FROM teach_course_plan WHERE deleted=0 AND term_id=? AND status IN ('APPROVED','SUBMITTED') " +
                        " AND (? IS NULL OR dept_id=?)", dto.getFromTermId(), dto.getDeptId(), dto.getDeptId());
        int copied = 0;
        for (Map<String, Object> row : plans) {
            Long courseId = TeachingSupport.asLong(row.get("course_id"));
            Long deptId = TeachingSupport.asLong(row.get("dept_id"));
            Long exists = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM teach_course_plan WHERE deleted=0 AND term_id=? AND course_id=? AND dept_id=?",
                    Long.class, dto.getToTermId(), courseId, deptId);
            if (exists != null && exists > 0) {
                continue;
            }
            TeachCoursePlan plan = new TeachCoursePlan();
            plan.setPlanCode("CP" + dto.getToTermId() + "-" + courseId + "-" + System.currentTimeMillis() % 100000);
            plan.setTermId(dto.getToTermId());
            plan.setCourseId(courseId);
            plan.setDeptId(deptId);
            plan.setProgramId(TeachingSupport.asLong(row.get("program_id")));
            plan.setGradeYear(TeachingSupport.asInt(row.get("grade_year"), 0));
            plan.setMajorId(TeachingSupport.asLong(row.get("major_id")));
            plan.setDirectionId(TeachingSupport.asLong(row.get("direction_id")));
            plan.setExpectedClassCount(TeachingSupport.asInt(row.get("expected_class_count"), 1));
            plan.setExpectedStudents(TeachingSupport.asInt(row.get("expected_students"), 0));
            plan.setStatus("DRAFT");
            plan.setRemark("由学期 " + dto.getFromTermId() + " 复制");
            planMapper.insert(plan);
            copied++;
        }
        return copied;
    }

    /**
     * 按开课计划的预计班级数生成教学班；课程学分/学时从课程库快照，容量按预计人数均分。
     */
    @Transactional
    public int generateClasses(Long id, TeachingDtos.GenerateClassesDTO dto) {
        TeachCoursePlan plan = requireStatus(id, "APPROVED");
        Long exists = jdbc.queryForObject("SELECT COUNT(*) FROM teach_class WHERE deleted=0 AND plan_id=?", Long.class, id);
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.PLAN_HAS_CLASS);
        }
        List<Map<String, Object>> courses = jdbc.queryForList(
                "SELECT course_code AS courseCode, course_name AS courseName, credit, total_hours AS totalHours, " +
                        " dept_id AS deptId FROM base_course WHERE id=? AND deleted=0", plan.getCourseId());
        if (courses.isEmpty()) {
            throw new BizException(ErrorCode.COURSE_NOT_FOUND);
        }
        Map<String, Object> course = courses.get(0);
        int count = dto.getClassCount() == null ? plan.getExpectedClassCount() : dto.getClassCount();
        count = Math.max(1, Math.min(count, 20));
        int totalStudents = plan.getExpectedStudents() == null ? 0 : plan.getExpectedStudents();
        int capacity = totalStudents > 0 ? Math.max(1, (int) Math.ceil(totalStudents * 1.0 / count)) : 50;
        for (int i = 1; i <= count; i++) {
            TeachClass c = new TeachClass();
            c.setPlanId(plan.getId());
            c.setClassCode(plan.getPlanCode() + "-" + String.format("%02d", i));
            c.setClassName(course.get("courseName") + "教学班" + i);
            c.setCourseId(plan.getCourseId());
            c.setTermId(plan.getTermId());
            c.setDeptId(plan.getDeptId());
            c.setClassType("NORMAL");
            c.setCredit(TeachingSupport.asDecimal(course.get("credit")));
            c.setTotalHours(TeachingSupport.asInt(course.get("totalHours"), 0));
            c.setCapacity(capacity);
            c.setSelectedCount(0);
            c.setStatus("OPEN");
            c.setCampus("主校区");
            classMapper.insert(c);
        }
        return count;
    }

    private TeachCoursePlan requireDraft(Long id) {
        return requireStatus(id, "DRAFT");
    }

    private TeachCoursePlan requireStatus(Long id, String status) {
        TeachCoursePlan plan = planMapper.selectById(id);
        if (plan == null || Integer.valueOf(1).equals(plan.getDeleted())) {
            throw new BizException(ErrorCode.COURSE_PLAN_NOT_FOUND);
        }
        if (!status.equals(plan.getStatus())) {
            throw new BizException(ErrorCode.PLAN_STATUS, "当前状态为 " + plan.getStatus() + "，要求 " + status);
        }
        return plan;
    }

    private void validateRefs(Long termId, Long courseId, Long deptId) {
        Long term = jdbc.queryForObject("SELECT COUNT(*) FROM base_term WHERE deleted=0 AND status=1 AND id=?", Long.class, termId);
        if (term == null || term == 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "学期不存在或已停用");
        }
        Long course = jdbc.queryForObject("SELECT COUNT(*) FROM base_course WHERE deleted=0 AND status=1 AND id=?", Long.class, courseId);
        if (course == null || course == 0) {
            throw new BizException(ErrorCode.COURSE_NOT_FOUND);
        }
        Long dept = jdbc.queryForObject("SELECT COUNT(*) FROM sys_dept WHERE deleted=0 AND status=1 AND id=?", Long.class, deptId);
        if (dept == null || dept == 0) {
            throw new BizException(ErrorCode.DEPT_NOT_FOUND);
        }
    }

    private String appendRemark(String old, String text) {
        String base = old == null ? "" : old;
        return (base + " " + text).trim();
    }
}