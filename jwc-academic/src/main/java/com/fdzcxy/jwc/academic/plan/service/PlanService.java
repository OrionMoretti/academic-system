package com.fdzcxy.jwc.academic.plan.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fdzcxy.jwc.academic.plan.entity.*;
import com.fdzcxy.jwc.academic.plan.mapper.*;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 培养方案版本管理服务。
 *
 * <p>状态机：DRAFT -> PUBLISHED -> ARCHIVED。
 * 发布前必须通过 15 项校验；发布动作使用状态 CAS，避免两个管理员同时发布同一版本；
 * 发布成功后把同专业/方向/年级/学习形式的旧 PUBLISHED 自动归档，保证任意时刻只有一个生效版本。</p>
 */
@Service
@RequiredArgsConstructor
public class PlanService {

    private static final List<String> SIX_ROOT_TYPES = List.of(
            "GENERAL_REQUIRED", "DISCIPLINE_REQUIRED", "MAJOR_REQUIRED",
            "ELECTIVE", "PRACTICE", "THESIS");

    private final PlanProgramMapper programMapper;
    private final PlanProgramCourseMapper programCourseMapper;
    private final PlanCoursePrerequisiteMapper planPrerequisiteMapper;
    private final PlanCreditRequirementMapper requirementMapper;
    private final PlanCreditSubstitutionMapper substitutionMapper;
    private final JdbcTemplate jdbc;

    public PageResult<Map<String, Object>> page(long pageNum, long pageSize, Map<String, String> params) {
        StringBuilder where = new StringBuilder(" WHERE p.deleted = 0");
        List<Object> args = new ArrayList<>();
        String keyword = params.get("keyword");
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (p.program_code LIKE ? OR p.program_name LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        addEq(where, args, "p.status", params.get("status"));
        addEq(where, args, "p.major_id", params.get("majorId"));
        addEq(where, args, "p.grade_year", params.get("gradeYear"));
        addEq(where, args, "p.study_form", params.get("studyForm"));
        addEq(where, args, "p.dept_id", params.get("deptId"));
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM plan_program p" + where, Long.class, args.toArray());
        long page = Math.max(pageNum, 1);
        long size = Math.min(Math.max(pageSize, 1), 100);
        args.add(size);
        args.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT p.id, p.program_code AS programCode, p.program_name AS programName, " +
                        "p.major_id AS majorId, m.major_name AS majorName, p.direction_id AS directionId, " +
                        "d.direction_name AS directionName, p.grade_year AS gradeYear, p.study_form AS studyForm, " +
                        "p.version_no AS versionNo, p.total_credits AS totalCredits, p.duration_years AS durationYears, " +
                        "p.status, p.effective_term_id AS effectiveTermId, t.term_code AS effectiveTermName, " +
                        "p.published_time AS publishedTime, p.dept_id AS deptId, dp.dept_name AS deptName " +
                        "FROM plan_program p " +
                        "LEFT JOIN base_major m ON m.id = p.major_id " +
                        "LEFT JOIN base_major_direction d ON d.id = p.direction_id " +
                        "LEFT JOIN base_term t ON t.id = p.effective_term_id " +
                        "LEFT JOIN sys_dept dp ON dp.id = p.dept_id " + where +
                        " ORDER BY p.grade_year DESC, p.version_no DESC LIMIT ? OFFSET ?", args.toArray());
        return PageResult.of(rows, total == null ? 0 : total, page, size);
    }

    private void addEq(StringBuilder where, List<Object> args, String column, String value) {
        if (value != null && !value.isBlank()) {
            where.append(" AND ").append(column).append(" = ?");
            args.add(value);
        }
    }

    public Map<String, Object> detail(Long id) {
        List<Map<String, Object>> list = jdbc.queryForList(
                "SELECT p.*, m.major_name AS majorName, d.direction_name AS directionName, " +
                        "dp.dept_name AS deptName, t.term_code AS effectiveTermName " +
                        "FROM plan_program p LEFT JOIN base_major m ON m.id=p.major_id " +
                        "LEFT JOIN base_major_direction d ON d.id=p.direction_id " +
                        "LEFT JOIN sys_dept dp ON dp.id=p.dept_id " +
                        "LEFT JOIN base_term t ON t.id=p.effective_term_id " +
                        "WHERE p.id=? AND p.deleted=0", id);
        if (list.isEmpty()) {
            throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        }
        Map<String, Object> row = new LinkedHashMap<>();
        list.get(0).forEach((key, value) -> row.put(toCamel(key), value));
        row.put("courseCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM plan_program_course WHERE program_id=? AND deleted=0", Long.class, id));
        row.put("requirementCount", jdbc.queryForObject(
                "SELECT COUNT(*) FROM plan_credit_requirement WHERE program_id=? AND deleted=0", Long.class, id));
        return row;
    }

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        Long majorId = longValue(body.get("majorId"));
        if (majorId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "majorId 不能为空");
        }
        Map<String, Object> major = jdbc.queryForMap(
                "SELECT major_code, major_name, dept_id, standard_duration, graduation_credits FROM base_major WHERE id=? AND deleted=0", majorId);
        String programCode = str(body.get("programCode"));
        if (programCode == null) {
            programCode = major.get("major_code") + "-" + body.get("gradeYear");
        }
        Long maxVersion = jdbc.queryForObject(
                "SELECT COALESCE(MAX(version_no),0) FROM plan_program WHERE program_code=? AND deleted=0", Long.class, programCode);
        PlanProgram p = new PlanProgram();
        p.setProgramCode(programCode);
        p.setProgramName(str(body.getOrDefault("programName", major.get("major_name") + "培养方案")));
        p.setMajorId(majorId);
        p.setDirectionId(longValue(body.get("directionId")));
        p.setGradeYear(intValue(body.get("gradeYear")));
        p.setStudyForm(str(body.getOrDefault("studyForm", "FULL_TIME")));
        p.setVersionNo(maxVersion == null ? 1 : maxVersion.intValue() + 1);
        p.setTotalCredits(decimal(body.get("totalCredits"), (BigDecimal) major.get("graduation_credits")));
        p.setDurationYears(decimal(body.get("durationYears"), (BigDecimal) major.get("standard_duration")));
        p.setStatus("DRAFT");
        p.setDeptId(longValue(body.getOrDefault("deptId", major.get("dept_id"))));
        p.setRemark(str(body.get("remark")));
        programMapper.insert(p);
        return detail(p.getId());
    }

    @Transactional
    public Map<String, Object> update(Long id, Map<String, Object> body) {
        PlanProgram p = requireDraft(id);
        if (body.containsKey("programName")) p.setProgramName(str(body.get("programName")));
        if (body.containsKey("directionId")) p.setDirectionId(longValue(body.get("directionId")));
        if (body.containsKey("totalCredits")) p.setTotalCredits(decimal(body.get("totalCredits"), p.getTotalCredits()));
        if (body.containsKey("durationYears")) p.setDurationYears(decimal(body.get("durationYears"), p.getDurationYears()));
        if (body.containsKey("remark")) p.setRemark(str(body.get("remark")));
        programMapper.updateById(p);
        return detail(id);
    }

    @Transactional
    public void delete(Long id) {
        PlanProgram p = requireDraft(id);
        programMapper.deleteById(p.getId());
        programCourseMapper.delete(new QueryWrapper<PlanProgramCourse>().eq("program_id", id));
        requirementMapper.delete(new QueryWrapper<PlanCreditRequirement>().eq("program_id", id));
        substitutionMapper.delete(new QueryWrapper<PlanCreditSubstitution>().eq("program_id", id));
    }

    public List<Map<String, Object>> courses(Long programId) {
        return jdbc.queryForList(
                "SELECT pc.id AS programCourseId, pc.course_id AS courseId, c.course_code AS courseCode, " +
                        "c.course_name AS courseName, pc.term_no AS termNo, pc.category_id AS categoryId, " +
                        "cat.category_name AS categoryName, pc.credit, pc.total_hours AS totalHours, " +
                        "pc.theory_hours AS theoryHours, pc.experiment_hours AS experimentHours, " +
                        "pc.practice_hours AS practiceHours, pc.assess_type AS assessType, " +
                        "pc.course_attr AS courseAttr, pc.sort_no AS sortNo, pc.remark, c.score_mode AS scoreMode " +
                        "FROM plan_program_course pc JOIN base_course c ON c.id=pc.course_id " +
                        "LEFT JOIN base_course_category cat ON cat.id=pc.category_id " +
                        "WHERE pc.program_id=? AND pc.deleted=0 ORDER BY pc.term_no, pc.sort_no, pc.id", programId);
    }

    @Transactional
    public Map<String, Object> addCourse(Long programId, Map<String, Object> body) {
        PlanProgram p = requireDraft(programId);
        Long courseId = longValue(body.get("courseId"));
        Long categoryId = longValue(body.get("categoryId"));
        Integer termNo = intValue(body.get("termNo"));
        if (courseId == null || categoryId == null || termNo == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "courseId、categoryId、termNo 不能为空");
        }
        Map<String, Object> course = jdbc.queryForMap(
                "SELECT credit,total_hours,theory_hours,experiment_hours,practice_hours,assess_type FROM base_course WHERE id=? AND deleted=0", courseId);
        if (categoryId != null) {
            requireLeafCategory(categoryId);
        }
        Long dup = jdbc.queryForObject(
                "SELECT COUNT(*) FROM plan_program_course WHERE program_id=? AND course_id=? AND deleted=0",
                Long.class, programId, courseId);
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "该课程已在方案中");
        }
        PlanProgramCourse pc = new PlanProgramCourse();
        pc.setProgramId(programId);
        pc.setCourseId(courseId);
        pc.setTermNo(termNo);
        pc.setCategoryId(categoryId);
        pc.setCredit(decimal(body.get("credit"), (BigDecimal) course.get("credit")));
        pc.setTotalHours(intValue(body.getOrDefault("totalHours", course.get("total_hours"))));
        pc.setTheoryHours(intValue(body.getOrDefault("theoryHours", course.get("theory_hours"))));
        pc.setExperimentHours(intValue(body.getOrDefault("experimentHours", course.get("experiment_hours"))));
        pc.setPracticeHours(intValue(body.getOrDefault("practiceHours", course.get("practice_hours"))));
        pc.setAssessType(str(body.getOrDefault("assessType", course.get("assess_type"))));
        pc.setCourseAttr(str(body.getOrDefault("courseAttr", "REQUIRED")));
        pc.setSortNo(intValue(body.getOrDefault("sortNo", 0)));
        pc.setRemark(str(body.get("remark")));
        programCourseMapper.insert(pc);
        return courses(programId).stream().filter(m -> Objects.equals(m.get("programCourseId"), pc.getId())).findFirst().orElse(Map.of());
    }

    @Transactional
    public void updateCourse(Long programId, Long programCourseId, Map<String, Object> body) {
        requireDraft(programId);
        PlanProgramCourse pc = programCourseMapper.selectById(programCourseId);
        if (pc == null || !Objects.equals(pc.getProgramId(), programId)) {
            throw new BizException(ErrorCode.PLAN_COURSE_NOT_FOUND);
        }
        if (body.containsKey("termNo")) pc.setTermNo(intValue(body.get("termNo")));
        if (body.containsKey("categoryId")) {
            Long categoryId = longValue(body.get("categoryId"));
            requireLeafCategory(categoryId);
            pc.setCategoryId(categoryId);
        }
        if (body.containsKey("credit")) pc.setCredit(decimal(body.get("credit"), pc.getCredit()));
        if (body.containsKey("courseAttr")) pc.setCourseAttr(str(body.get("courseAttr")));
        if (body.containsKey("sortNo")) pc.setSortNo(intValue(body.get("sortNo")));
        if (body.containsKey("remark")) pc.setRemark(str(body.get("remark")));
        programCourseMapper.updateById(pc);
    }

    @Transactional
    public void deleteCourse(Long programId, Long programCourseId) {
        requireDraft(programId);
        PlanProgramCourse pc = programCourseMapper.selectById(programCourseId);
        if (pc == null || !Objects.equals(pc.getProgramId(), programId)) {
            throw new BizException(ErrorCode.PLAN_COURSE_NOT_FOUND);
        }
        planPrerequisiteMapper.delete(new QueryWrapper<PlanCoursePrerequisite>()
                .eq("program_course_id", programCourseId)
                .or().eq("pre_program_course_id", programCourseId));
        programCourseMapper.deleteById(programCourseId);
    }

    public List<Map<String, Object>> requirements(Long programId) {
        return jdbc.queryForList(
                "SELECT r.id, r.category_id AS categoryId, c.category_code AS categoryCode, " +
                        "c.category_name AS categoryName, c.category_type AS categoryType, c.level, " +
                        "r.required_credits AS requiredCredits, r.elective_credits AS electiveCredits, r.remark " +
                        "FROM plan_credit_requirement r JOIN base_course_category c ON c.id=r.category_id " +
                        "WHERE r.program_id=? AND r.deleted=0 ORDER BY c.level, c.sort_no, c.id", programId);
    }

    @Transactional
    public Map<String, Object> replaceRequirements(Long programId, List<Map<String, Object>> items) {
        PlanProgram p = requireDraft(programId);
        requirementMapper.delete(new QueryWrapper<PlanCreditRequirement>().eq("program_id", programId));
        BigDecimal sum = BigDecimal.ZERO;
        for (Map<String, Object> item : items) {
            Long categoryId = longValue(item.get("categoryId"));
            BigDecimal required = decimal(item.get("requiredCredits"), BigDecimal.ZERO);
            if (categoryId == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "categoryId 不能为空");
            }
            Long exists = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM base_course_category WHERE id=? AND deleted=0", Long.class, categoryId);
            if (exists == null || exists == 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "课程类别不存在: " + categoryId);
            }
            PlanCreditRequirement r = new PlanCreditRequirement();
            r.setProgramId(programId);
            r.setCategoryId(categoryId);
            r.setRequiredCredits(required);
            r.setElectiveCredits(decimal(item.get("electiveCredits"), BigDecimal.ZERO));
            r.setRemark(str(item.get("remark")));
            requirementMapper.insert(r);
            sum = sum.add(required);
        }
        if (sum.compareTo(p.getTotalCredits()) != 0) {
            throw new BizException(ErrorCode.REQUIREMENT_SUM,
                    "分类要求学分合计 " + sum + " 与方案总学分 " + p.getTotalCredits() + " 不一致");
        }
        return Map.of("items", requirements(programId), "total", sum);
    }

    public List<Map<String, Object>> substitutions(Long programId) {
        return jdbc.queryForList(
                "SELECT s.id, s.source_category_id AS sourceCategoryId, sc.category_name AS sourceCategoryName, " +
                        "s.target_category_id AS targetCategoryId, tc.category_name AS targetCategoryName, " +
                        "s.max_credits AS maxCredits, s.effective_term_id AS effectiveTermId, s.status, s.remark " +
                        "FROM plan_credit_substitution s " +
                        "LEFT JOIN base_course_category sc ON sc.id=s.source_category_id " +
                        "LEFT JOIN base_course_category tc ON tc.id=s.target_category_id " +
                        "WHERE s.program_id=? AND s.deleted=0 ORDER BY s.id", programId);
    }

    @Transactional
    public Map<String, Object> replaceSubstitutions(Long programId, List<Map<String, Object>> items) {
        PlanProgram p = requireDraft(programId);
        substitutionMapper.delete(new QueryWrapper<PlanCreditSubstitution>().eq("program_id", programId));
        BigDecimal maxSum = BigDecimal.ZERO;
        for (Map<String, Object> item : items) {
            Long source = longValue(item.get("sourceCategoryId"));
            Long target = longValue(item.get("targetCategoryId"));
            BigDecimal max = decimal(item.get("maxCredits"), BigDecimal.ZERO);
            if (source == null || target == null || source.equals(target)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "替代规则的源/目标类别不能为空且不能相同");
            }
            PlanCreditSubstitution s = new PlanCreditSubstitution();
            s.setProgramId(programId);
            s.setSourceCategoryId(source);
            s.setTargetCategoryId(target);
            s.setMaxCredits(max);
            s.setEffectiveTermId(longValue(item.get("effectiveTermId")));
            s.setStatus(intValue(item.getOrDefault("status", 1)));
            s.setRemark(str(item.get("remark")));
            substitutionMapper.insert(s);
            maxSum = maxSum.add(max);
        }
        return Map.of("items", substitutions(programId), "maxCredits", maxSum);
    }

    public List<Map<String, Object>> prerequisites(Long programId) {
        return jdbc.queryForList(
                "SELECT pp.id, pp.program_course_id AS programCourseId, c1.course_code AS courseCode, " +
                        "c1.course_name AS courseName, pp.pre_program_course_id AS preProgramCourseId, " +
                        "c2.course_code AS preCourseCode, c2.course_name AS preCourseName, pp.min_score AS minScore, " +
                        "pp.allow_concurrent AS allowConcurrent " +
                        "FROM plan_course_prerequisite pp " +
                        "JOIN plan_program_course pc1 ON pc1.id=pp.program_course_id " +
                        "JOIN base_course c1 ON c1.id=pc1.course_id " +
                        "JOIN plan_program_course pc2 ON pc2.id=pp.pre_program_course_id " +
                        "JOIN base_course c2 ON c2.id=pc2.course_id " +
                        "WHERE pp.deleted=0 AND pc1.program_id=? ORDER BY pp.id", programId);
    }

    @Transactional
    public void addPrerequisite(Long programId, Map<String, Object> body) {
        requireDraft(programId);
        Long course = longValue(body.get("programCourseId"));
        Long pre = longValue(body.get("preProgramCourseId"));
        if (course == null || pre == null || course.equals(pre)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "方案课程与先修课程不能为空且不能相同");
        }
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM plan_program_course WHERE program_id=? AND id IN (?,?) AND deleted=0",
                Long.class, programId, course, pre);
        if (count == null || count < 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "先修关系两端的课程必须属于当前方案");
        }
        PlanCoursePrerequisite pp = new PlanCoursePrerequisite();
        pp.setProgramCourseId(course);
        pp.setPreProgramCourseId(pre);
        pp.setMinScore(decimal(body.get("minScore"), new BigDecimal("60")));
        pp.setAllowConcurrent(intValue(body.getOrDefault("allowConcurrent", 0)));
        planPrerequisiteMapper.insert(pp);
    }

    @Transactional
    public void deletePrerequisite(Long programId, Long id) {
        requireDraft(programId);
        planPrerequisiteMapper.deleteById(id);
    }

    /** 发布前校验；返回 errors/warnings，不抛异常，供前端逐条展示。 */
    public Map<String, Object> validate(Long programId) {
        PlanProgram p = programMapper.selectById(programId);
        if (p == null) {
            throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        }
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, Object> major = jdbc.queryForMap(
                "SELECT graduation_credits FROM base_major WHERE id=? AND deleted=0", p.getMajorId());
        BigDecimal majorCredits = (BigDecimal) major.get("graduation_credits");
        if (p.getTotalCredits() == null || p.getTotalCredits().compareTo(majorCredits) != 0) {
            errors.add("方案总学分 " + p.getTotalCredits() + " 与专业毕业学分 " + majorCredits + " 不一致");
        }
        List<Map<String, Object>> courses = courses(programId);
        BigDecimal courseSum = courses.stream()
                .map(m -> (BigDecimal) m.get("credit"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (courseSum.compareTo(p.getTotalCredits()) != 0) {
            errors.add("方案课程学分合计 " + courseSum + " 与总学分 " + p.getTotalCredits() + " 不一致");
        }
        for (Map<String, Object> c : courses) {
            BigDecimal credit = (BigDecimal) c.get("credit");
            if (credit == null || credit.remainder(new BigDecimal("0.5")).compareTo(BigDecimal.ZERO) != 0) {
                errors.add("课程 " + c.get("courseCode") + " 学分不是 0.5 的整数倍");
            }
            Object attr = c.get("courseAttr");
            if (attr == null) {
                errors.add("课程 " + c.get("courseCode") + " 缺少修读属性");
            }
        }
        List<Map<String, Object>> reqs = requirements(programId);
        for (String type : SIX_ROOT_TYPES) {
            // 只统计六大根类别（category_code 与根类型同名）；院选课是 ELECTIVE 下的子类别，单独一行要求
            long count = reqs.stream().filter(r -> type.equals(r.get("categoryCode"))).count();
            if (count == 0) {
                errors.add("缺少六大课程类别之一的学分要求: " + type);
            } else if (count > 1) {
                errors.add("六大课程类别只能有一行要求: " + type);
            }
        }
        BigDecimal reqSum = reqs.stream()
                .map(r -> (BigDecimal) r.get("requiredCredits"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (reqSum.compareTo(p.getTotalCredits()) != 0) {
            errors.add("分类要求学分合计 " + reqSum + " 与总学分 " + p.getTotalCredits() + " 不一致");
        }
        // 方案内先修：学期顺序 + 环检测
        List<Map<String, Object>> prereqs = prerequisites(programId);
        Map<Long, Integer> termByPc = new HashMap<>();
        for (Map<String, Object> c : courses) {
            termByPc.put(((Number) c.get("programCourseId")).longValue(), ((Number) c.get("termNo")).intValue());
        }
        Map<Long, List<Long>> graph = new HashMap<>();
        for (Map<String, Object> pp : prereqs) {
            Long cur = ((Number) pp.get("programCourseId")).longValue();
            Long pre = ((Number) pp.get("preProgramCourseId")).longValue();
            Integer curTerm = termByPc.get(cur);
            Integer preTerm = termByPc.get(pre);
            if (curTerm != null && preTerm != null && preTerm >= curTerm) {
                errors.add("先修课程 " + pp.get("preCourseCode") + " 的学期必须早于 " + pp.get("courseCode"));
            }
            graph.computeIfAbsent(cur, k -> new ArrayList<>()).add(pre);
        }
        if (hasCycle(graph)) {
            errors.add("方案内先修课程存在循环依赖");
        }
        // 理论-实验捆绑
        List<Map<String, Object>> links = jdbc.queryForList(
                "SELECT bl.course_id AS courseId, bl.linked_course_id AS linkedCourseId FROM base_course_link bl " +
                        "WHERE bl.deleted=0 AND bl.must_together=1 AND bl.link_type='THEORY_LAB'");
        Map<Long, Integer> termByCourse = new HashMap<>();
        for (Map<String, Object> c : courses) {
            termByCourse.put(((Number) c.get("courseId")).longValue(), ((Number) c.get("termNo")).intValue());
        }
        for (Map<String, Object> link : links) {
            Long a = ((Number) link.get("courseId")).longValue();
            Long b = ((Number) link.get("linkedCourseId")).longValue();
            if (termByCourse.containsKey(a) || termByCourse.containsKey(b)) {
                if (!Objects.equals(termByCourse.get(a), termByCourse.get(b))) {
                    errors.add("理论课与实验课必须同方案同学期: courseId " + a + " / " + b);
                }
            }
        }
        if (p.getEffectiveTermId() == null) {
            warnings.add("未指定生效学期，发布时将使用当前学期");
        }
        return Map.of("valid", errors.isEmpty(), "errors", errors, "warnings", warnings);
    }

    private boolean hasCycle(Map<Long, List<Long>> graph) {
        Map<Long, Integer> state = new HashMap<>();
        for (Long node : graph.keySet()) {
            if (dfs(node, graph, state)) {
                return true;
            }
        }
        return false;
    }

    private boolean dfs(Long node, Map<Long, List<Long>> graph, Map<Long, Integer> state) {
        Integer s = state.get(node);
        if (s != null && s == 1) return true;
        if (s != null && s == 2) return false;
        state.put(node, 1);
        for (Long next : graph.getOrDefault(node, List.of())) {
            if (dfs(next, graph, state)) return true;
        }
        state.put(node, 2);
        return false;
    }

    @Transactional
    public Map<String, Object> publish(Long programId, Long effectiveTermId) {
        PlanProgram p = programMapper.selectById(programId);
        if (p == null) {
            throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        }
        if (!"DRAFT".equals(p.getStatus())) {
            throw new BizException(ErrorCode.PLAN_STATUS, "只有草稿状态的方案可以发布");
        }
        Map<String, Object> validation = validate(programId);
        @SuppressWarnings("unchecked")
        List<String> errors = (List<String>) validation.get("errors");
        if (!errors.isEmpty()) {
            throw new BizException(ErrorCode.REQUIREMENT_SUM, String.join("；", errors));
        }
        if (effectiveTermId == null) {
            effectiveTermId = currentTermId();
        }
        Long termExists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_term WHERE id=? AND deleted=0 AND status=1", Long.class, effectiveTermId);
        if (termExists == null || termExists == 0) {
            throw new BizException(ErrorCode.TERM_NOT_FOUND);
        }
        int updated = jdbc.update("UPDATE plan_program SET status='PUBLISHED', effective_term_id=?, published_by=?, " +
                        "published_time=? WHERE id=? AND status='DRAFT' AND deleted=0",
                effectiveTermId, currentUserId(), LocalDateTime.now(), programId);
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        jdbc.update("UPDATE plan_program SET status='ARCHIVED' WHERE id<>? AND status='PUBLISHED' AND deleted=0 " +
                        "AND major_id=? AND grade_year=? AND study_form=? AND " +
                        "(direction_id=? OR (direction_id IS NULL AND ? IS NULL))",
                programId, p.getMajorId(), p.getGradeYear(), p.getStudyForm(), p.getDirectionId(), p.getDirectionId());
        return detail(programId);
    }

    @Transactional
    public Map<String, Object> archive(Long programId) {
        PlanProgram p = programMapper.selectById(programId);
        if (p == null) throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        if (!"PUBLISHED".equals(p.getStatus())) {
            throw new BizException(ErrorCode.PLAN_STATUS, "只有已发布方案可以归档");
        }
        p.setStatus("ARCHIVED");
        programMapper.updateById(p);
        return detail(programId);
    }

    @Transactional
    public Map<String, Object> copy(Long programId) {
        PlanProgram src = programMapper.selectById(programId);
        if (src == null) throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        Long maxVersion = jdbc.queryForObject(
                "SELECT COALESCE(MAX(version_no),0) FROM plan_program WHERE program_code=? AND deleted=0", Long.class, src.getProgramCode());
        PlanProgram copy = new PlanProgram();
        copy.setProgramCode(src.getProgramCode());
        copy.setProgramName(src.getProgramName());
        copy.setMajorId(src.getMajorId());
        copy.setDirectionId(src.getDirectionId());
        copy.setGradeYear(src.getGradeYear());
        copy.setStudyForm(src.getStudyForm());
        copy.setVersionNo(maxVersion == null ? 1 : maxVersion.intValue() + 1);
        copy.setTotalCredits(src.getTotalCredits());
        copy.setDurationYears(src.getDurationYears());
        copy.setStatus("DRAFT");
        copy.setDeptId(src.getDeptId());
        copy.setRemark("复制自 v" + src.getVersionNo());
        programMapper.insert(copy);
        Map<Long, Long> courseIdMap = new HashMap<>();
        for (PlanProgramCourse pc : programCourseMapper.selectList(
                new QueryWrapper<PlanProgramCourse>().eq("program_id", programId))) {
            PlanProgramCourse n = new PlanProgramCourse();
            n.setProgramId(copy.getId());
            n.setCourseId(pc.getCourseId());
            n.setTermNo(pc.getTermNo());
            n.setCategoryId(pc.getCategoryId());
            n.setCredit(pc.getCredit());
            n.setTotalHours(pc.getTotalHours());
            n.setTheoryHours(pc.getTheoryHours());
            n.setExperimentHours(pc.getExperimentHours());
            n.setPracticeHours(pc.getPracticeHours());
            n.setAssessType(pc.getAssessType());
            n.setCourseAttr(pc.getCourseAttr());
            n.setSortNo(pc.getSortNo());
            n.setRemark(pc.getRemark());
            programCourseMapper.insert(n);
            courseIdMap.put(pc.getId(), n.getId());
        }
        for (PlanCoursePrerequisite pp : planPrerequisiteMapper.selectList(
                new QueryWrapper<PlanCoursePrerequisite>().in("program_course_id", courseIdMap.keySet()))) {
            PlanCoursePrerequisite n = new PlanCoursePrerequisite();
            n.setProgramCourseId(courseIdMap.get(pp.getProgramCourseId()));
            n.setPreProgramCourseId(courseIdMap.get(pp.getPreProgramCourseId()));
            n.setMinScore(pp.getMinScore());
            n.setAllowConcurrent(pp.getAllowConcurrent());
            planPrerequisiteMapper.insert(n);
        }
        for (PlanCreditRequirement r : requirementMapper.selectList(
                new QueryWrapper<PlanCreditRequirement>().eq("program_id", programId))) {
            PlanCreditRequirement n = new PlanCreditRequirement();
            n.setProgramId(copy.getId());
            n.setCategoryId(r.getCategoryId());
            n.setRequiredCredits(r.getRequiredCredits());
            n.setElectiveCredits(r.getElectiveCredits());
            n.setRemark(r.getRemark());
            requirementMapper.insert(n);
        }
        for (PlanCreditSubstitution s : substitutionMapper.selectList(
                new QueryWrapper<PlanCreditSubstitution>().eq("program_id", programId))) {
            PlanCreditSubstitution n = new PlanCreditSubstitution();
            n.setProgramId(copy.getId());
            n.setSourceCategoryId(s.getSourceCategoryId());
            n.setTargetCategoryId(s.getTargetCategoryId());
            n.setMaxCredits(s.getMaxCredits());
            n.setEffectiveTermId(s.getEffectiveTermId());
            n.setStatus(s.getStatus());
            n.setRemark(s.getRemark());
            substitutionMapper.insert(n);
        }
        return detail(copy.getId());
    }

    public Map<String, Object> effective(Long majorId, Long directionId, Integer gradeYear, String studyForm) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, program_code AS programCode, program_name AS programName, version_no AS versionNo, " +
                        "total_credits AS totalCredits, effective_term_id AS effectiveTermId " +
                        "FROM plan_program WHERE deleted=0 AND status='PUBLISHED' AND major_id=? AND grade_year=? " +
                        "AND study_form=? AND (direction_id=? OR (direction_id IS NULL AND ? IS NULL)) " +
                        "ORDER BY direction_id DESC, version_no DESC LIMIT 1",
                majorId, gradeYear, studyForm, directionId, directionId);
        if (rows.isEmpty()) throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        return rows.get(0);
    }

    public List<Map<String, Object>> versions(Long majorId, Integer gradeYear) {
        return jdbc.queryForList(
                "SELECT id, program_code AS programCode, program_name AS programName, version_no AS versionNo, status, " +
                        "total_credits AS totalCredits, published_time AS publishedTime " +
                        "FROM plan_program WHERE deleted=0 AND major_id=? AND grade_year=? ORDER BY version_no DESC",
                majorId, gradeYear);
    }

    public byte[] exportCsv(Long programId) {
        PlanProgram p = programMapper.selectById(programId);
        if (p == null) throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        StringBuilder sb = new StringBuilder();
        sb.append("学期,课程号,课程名,类别,学分,学时,考核方式,修读属性\n");
        for (Map<String, Object> c : courses(programId)) {
            sb.append(c.get("termNo")).append(',')
                    .append(csv(c.get("courseCode"))).append(',')
                    .append(csv(c.get("courseName"))).append(',')
                    .append(csv(c.get("categoryName"))).append(',')
                    .append(c.get("credit")).append(',')
                    .append(c.get("totalHours")).append(',')
                    .append(csv(c.get("assessType"))).append(',')
                    .append(csv(c.get("courseAttr"))).append('\n');
        }
        return ("\uFEFF" + sb).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private String csv(Object v) {
        if (v == null) return "";
        String s = v.toString().replace("\"", "\"\"");
        return s.contains(",") || s.contains("\"") ? "\"" + s + "\"" : s;
    }

    private PlanProgram requireDraft(Long id) {
        PlanProgram p = programMapper.selectById(id);
        if (p == null) throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        if (!"DRAFT".equals(p.getStatus())) {
            throw new BizException(ErrorCode.PLAN_NOT_DRAFT);
        }
        return p;
    }

    private void requireLeafCategory(Long categoryId) {
        Long children = jdbc.queryForObject(
                "SELECT COUNT(*) FROM base_course_category WHERE parent_id=? AND deleted=0", Long.class, categoryId);
        if (children != null && children > 0) {
            throw new BizException(ErrorCode.CATEGORY_NOT_LEAF);
        }
    }

    private Long currentTermId() {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM base_term WHERE is_current=1 AND status=1 AND deleted=0 LIMIT 1", Long.class);
        if (ids.isEmpty()) throw new BizException(ErrorCode.TERM_NOT_FOUND);
        return ids.get(0);
    }

    private Long currentUserId() {
        LoginUser user = SecurityUtils.getLoginUser();
        return user == null ? null : user.getUserId();
    }

    private static String str(Object v) {
        return v == null ? null : v.toString();
    }

    private static Long longValue(Object v) {
        if (v == null || v.toString().isBlank()) return null;
        return ((Number) v).longValue();
    }

    private static Integer intValue(Object v) {
        if (v == null || v.toString().isBlank()) return null;
        return ((Number) v).intValue();
    }

    private static BigDecimal decimal(Object v, BigDecimal defaultValue) {
        if (v == null || v.toString().isBlank()) return defaultValue;
        return new BigDecimal(v.toString());
    }

    /** 数据库列名转前端 JSON 驼峰字段，避免 detail 接口返回 snake_case 与列表接口不一致。 */
    private static String toCamel(String name) {
        if (name == null || !name.contains("_")) {
            return name;
        }
        StringBuilder sb = new StringBuilder(name.length());
        boolean upper = false;
        for (char c : name.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else if (upper) {
                sb.append(Character.toUpperCase(c));
                upper = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}