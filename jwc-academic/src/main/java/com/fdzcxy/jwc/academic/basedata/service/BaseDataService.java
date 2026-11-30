package com.fdzcxy.jwc.academic.basedata.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.basedata.entity.*;
import com.fdzcxy.jwc.academic.plan.entity.*;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import com.fdzcxy.jwc.system.entity.SysUser;
import com.fdzcxy.jwc.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 模块 2 基础数据通用 CRUD 服务。
 *
 * <p>13 类主数据字段结构相似，如果每类都写一套 Controller/Service，会产生大量重复代码。
 * 这里用“资源元数据 + MyBatis-Plus BaseMapper”统一实现分页、详情、增删改、唯一性与引用校验；
 * 培养方案有独立状态机，放在 {@link com.fdzcxy.jwc.academic.plan.service.PlanService}。</p>
 *
 * <p>资源白名单、字段白名单、引用检查全部在服务端维护，前端传任意表名都没用。</p>
 */
@Service
@RequiredArgsConstructor
public class BaseDataService {

    private final ObjectMapper objectMapper;
    private final JdbcTemplate jdbcTemplate;
    private final BaseDataScopeService scopeService;
    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;

    /** Spring 会把所有 BaseMapper 按 bean 名注入，例如 sysDeptMapper、baseMajorMapper。 */
    private final Map<String, BaseMapper> mappers;

    private final Map<String, Resource> resources = new LinkedHashMap<>();

    @jakarta.annotation.PostConstruct
    void init() {
        // 资源名与接口路径一致：/api/base/{resource}
        reg("depts", "sysDeptMapper", SysDept.class, "院系",
                List.of("dept_code", "dept_name"), List.of("dept_code", "dept_name", "dept_type"),
                List.of(List.of("dept_code")), null,
                List.of(new Ref("sys_dept", "parent_id", "存在下级院系"),
                        new Ref("base_major", "dept_id", "专业"),
                        new Ref("base_teacher", "dept_id", "教师"),
                        new Ref("sys_user", "dept_id", "用户")),
                List.of());
        reg("majors", "baseMajorMapper", BaseMajor.class, "专业",
                List.of("major_code", "major_name"), List.of("major_code", "major_name", "dept_id",
                        "discipline_type", "standard_duration", "graduation_credits"),
                List.of(List.of("major_code")), "dept_id",
                List.of(new Ref("base_major_direction", "major_id", "专业方向"),
                        new Ref("base_class", "major_id", "班级"),
                        new Ref("plan_program", "major_id", "培养方案")),
                List.of(new Fk("dept_id", "sys_dept")));
        reg("directions", "baseMajorDirectionMapper", BaseMajorDirection.class, "专业方向",
                List.of("direction_code", "direction_name"), List.of("major_id", "direction_code", "direction_name"),
                List.of(List.of("major_id", "direction_code")), null,
                List.of(new Ref("base_class", "direction_id", "班级"),
                        new Ref("plan_program", "direction_id", "培养方案")),
                List.of(new Fk("major_id", "base_major")));
        reg("grades", "baseGradeMapper", BaseGrade.class, "年级",
                List.of("grade_name"), List.of("grade_year", "grade_name", "enrollment_year"),
                List.of(List.of("grade_year")), null, List.of(), List.of());
        reg("classes", "baseClassMapper", BaseClass.class, "班级",
                List.of("class_code", "class_name"), List.of("class_code", "class_name", "major_id", "grade_year", "dept_id"),
                List.of(List.of("class_code")), "dept_id",
                List.of(new Ref("base_student", "class_id", "学生")),
                List.of(new Fk("major_id", "base_major"), new Fk("dept_id", "sys_dept")));
        reg("terms", "baseTermMapper", BaseTerm.class, "学期",
                List.of("term_code", "academic_year"), List.of("term_code", "academic_year", "term_no", "start_date", "end_date"),
                List.of(List.of("term_code")), null,
                List.of(new Ref("base_calendar", "term_id", "校历"),
                        new Ref("teach_class", "term_id", "教学班"),
                        new Ref("plan_program", "effective_term_id", "培养方案")),
                List.of());
        reg("calendars", "baseCalendarMapper", BaseCalendar.class, "校历",
                List.of("remark"), List.of("term_id", "calendar_date", "week_no", "weekday", "day_type"),
                List.of(List.of("term_id", "calendar_date")), null, List.of(),
                List.of(new Fk("term_id", "base_term")));
        reg("categories", "baseCourseCategoryMapper", BaseCourseCategory.class, "课程类别",
                List.of("category_code", "category_name"), List.of("category_code", "category_name", "category_type"),
                List.of(List.of("category_code")), null,
                List.of(new Ref("base_course", "category_id", "课程"),
                        new Ref("plan_program_course", "category_id", "方案课程"),
                        new Ref("plan_credit_requirement", "category_id", "学分要求")),
                List.of());
        reg("courses", "baseCourseMapper", BaseCourse.class, "课程",
                List.of("course_code", "course_name"), List.of("course_code", "course_name", "category_id",
                        "dept_id", "course_type", "credit", "assess_type", "score_mode"),
                List.of(List.of("course_code")), "dept_id",
                List.of(new Ref("plan_program_course", "course_id", "方案课程"),
                        new Ref("teach_class", "course_id", "教学班"),
                        new Ref("base_course_prerequisite", "course_id", "先修关系"),
                        new Ref("base_course_prerequisite", "pre_course_id", "先修关系"),
                        new Ref("base_teacher_course", "course_id", "教师任课资格")),
                List.of(new Fk("category_id", "base_course_category"), new Fk("dept_id", "sys_dept")));
        reg("buildings", "baseBuildingMapper", BaseBuilding.class, "教学楼",
                List.of("building_code", "building_name"), List.of("building_code", "building_name"),
                List.of(List.of("building_code")), null,
                List.of(new Ref("base_classroom", "building_id", "教室")), List.of());
        reg("classrooms", "baseClassroomMapper", BaseClassroom.class, "教室",
                List.of("room_no", "room_name"), List.of("building_id", "room_no", "capacity", "exam_capacity", "room_type"),
                List.of(List.of("building_id", "room_no")), null,
                List.of(new Ref("teach_schedule", "classroom_id", "排课")),
                List.of(new Fk("building_id", "base_building")));
        reg("teachers", "baseTeacherMapper", BaseTeacher.class, "教师",
                List.of("teacher_no", "teacher_name"), List.of("teacher_no", "teacher_name", "dept_id"),
                List.of(List.of("teacher_no")), "dept_id",
                List.of(new Ref("base_teacher_course", "teacher_id", "任课资格"),
                        new Ref("teach_class", "main_teacher_id", "教学班"),
                        new Ref("teach_class_teacher", "teacher_id", "教学班")),
                List.of(new Fk("dept_id", "sys_dept")));
        reg("teacher-courses", "baseTeacherCourseMapper", BaseTeacherCourse.class, "教师任课资格",
                List.of(), List.of("teacher_id", "course_id"),
                List.of(List.of("teacher_id", "course_id")), null, List.of(),
                List.of(new Fk("teacher_id", "base_teacher"), new Fk("course_id", "base_course")));
        // 时间片是全校统一字典，模块 2 只读；前端没有维护入口。
        reg("time-slots", "baseTimeSlotMapper", BaseTimeSlot.class, "时间片",
                List.of("slot_code"), List.of(), List.of(), null, List.of(), List.of());
        reg("course-prerequisites", "baseCoursePrerequisiteMapper", BaseCoursePrerequisite.class, "课程先修关系",
                List.of(), List.of("course_id", "pre_course_id"),
                List.of(List.of("course_id", "pre_course_id")), null, List.of(),
                List.of(new Fk("course_id", "base_course"), new Fk("pre_course_id", "base_course")));
        reg("course-links", "baseCourseLinkMapper", BaseCourseLink.class, "课程捆绑关系",
                List.of("link_type"), List.of("course_id", "linked_course_id", "link_type"),
                List.of(List.of("course_id", "linked_course_id", "link_type")), null, List.of(),
                List.of(new Fk("course_id", "base_course"), new Fk("linked_course_id", "base_course")));
    }

    private void reg(String name, String bean, Class<? extends BaseEntity> type, String label,
                     List<String> keywordFields, List<String> requiredFields,
                     List<List<String>> uniqueGroups, String deptField,
                     List<Ref> refs, List<Fk> fks) {
        BaseMapper mapper = mappers.get(bean);
        if (mapper == null) {
            throw new IllegalStateException("缺少 Mapper bean: " + bean);
        }
        resources.put(name, new Resource(name, label, type, mapper, keywordFields,
                requiredFields, uniqueGroups, deptField, refs, fks));
    }

    /** 分页查询；支持 keyword 模糊搜索和与实体字段同名的精确筛选。 */
    public PageResult<Map<String, Object>> page(String resourceName, long pageNum, long pageSize,
                                                Map<String, String> params) {
        Resource r = resource(resourceName);
        QueryWrapper<Object> qw = new QueryWrapper<>();
        String keyword = params.get("keyword");
        if (keyword != null && !keyword.isBlank() && !r.keywordFields.isEmpty()) {
            qw.and(w -> {
                boolean first = true;
                for (String f : r.keywordFields) {
                    if (first) {
                        w.like(f, keyword);
                        first = false;
                    } else {
                        w.or().like(f, keyword);
                    }
                }
            });
        }
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (Set.of("pageNum", "pageSize", "keyword", "orderBy", "orderDirection").contains(e.getKey())
                    || e.getValue() == null || e.getValue().isBlank()) {
                continue;
            }
            String field = e.getKey();
            if (fieldExists(r.type, field)) {
                qw.eq(camelToSnake(field), e.getValue());
            }
        }
        // 秘书只看到本系数据；管理员看全部。
        Long scopeDept = scopeService.scopeDeptIdFor(r.deptField);
        if (scopeDept != null) {
            qw.eq(r.deptField, scopeDept);
        }
        if (fieldExists(r.type, "status") && !params.containsKey("status")) {
            qw.orderByDesc("status");
        }
        qw.orderByAsc(hasField(r.type, "sortNo") ? "sort_no" : "id");
        Page<Object> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        com.baomidou.mybatisplus.core.metadata.IPage<Object> result = r.mapper.selectPage(page, qw);
        List<Map<String, Object>> rows = result.getRecords().stream()
                .map(this::toMap).collect(Collectors.toList());
        return PageResult.of(rows, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public Map<String, Object> get(String resourceName, Long id) {
        Resource r = resource(resourceName);
        Object entity = r.mapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        checkScope(r, entity);
        return toMap(entity);
    }

    @Transactional
    public Map<String, Object> create(String resourceName, Map<String, Object> body) {
        Resource r = resource(resourceName);
        Object entity = objectMapper.convertValue(body, r.type);
        validateRequired(r, entity);
        checkScopeOnWrite(r, entity);
        checkUnique(r, entity, null);
        checkForeignKeys(r, entity);
        beforeCreate(r, entity);
        try {
            r.mapper.insert(entity);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.DUPLICATE);
        }
        return toMap(entity);
    }

    @Transactional
    public Map<String, Object> update(String resourceName, Long id, Map<String, Object> body) {
        Resource r = resource(resourceName);
        Object old = r.mapper.selectById(id);
        if (old == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        checkScope(r, old);
        Object entity = objectMapper.convertValue(body, r.type);
        setField(entity, "id", id);
        validateRequiredForUpdate(r, entity, old);
        checkScopeOnWrite(r, entity);
        checkUnique(r, entity, id);
        checkForeignKeys(r, entity);
        if (r.name.equals("teachers") && getField(entity, "userId") == null) {
            setField(entity, "userId", getField(old, "userId"));
        }
        try {
            r.mapper.updateById(entity);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.DUPLICATE);
        }
        return toMap(r.mapper.selectById(id));
    }

    @Transactional
    public void delete(String resourceName, Long id) {
        Resource r = resource(resourceName);
        Object entity = r.mapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        checkScope(r, entity);
        for (Ref ref : r.refs) {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM " + ref.table + " WHERE " + ref.column + " = ? AND deleted = 0",
                    Long.class, id);
            if (count != null && count > 0) {
                throw new BizException(ErrorCode.DATA_REFERENCED, ref.message + "引用了该数据，不能删除，只能停用");
            }
        }
        r.mapper.deleteById(id);
    }

    /** 树形结构，模块 2 只有院系和课程类别。 */
    public List<Map<String, Object>> tree(String resourceName) {
        Resource r = resource(resourceName);
        if (!r.name.equals("depts") && !r.name.equals("categories")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该资源不支持树形结构");
        }
        QueryWrapper<Object> qw = new QueryWrapper<>();
        qw.orderByAsc("sort_no").orderByAsc("id");
        List<Object> all = r.mapper.selectList(qw);
        Map<Long, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Object e : all) {
            Map<String, Object> node = toMap(e);
            node.put("children", new ArrayList<Map<String, Object>>());
            nodes.put(asLong(node.get("id")), node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> node : nodes.values()) {
            Long parentId = asLong(node.get("parentId"));
            Map<String, Object> parent = parentId == null ? null : nodes.get(parentId);
            if (parent == null) {
                roots.add(node);
            } else {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(node);
            }
        }
        return roots;
    }

    /** 下拉选项：只暴露 id/name/code，避免把整表字段带到前端。 */
    public List<Map<String, Object>> options(String type) {
        String table;
        String name;
        String code;
        String extraWhere = "deleted = 0";
        switch (type) {
            case "dept" -> { table = "sys_dept"; name = "dept_name"; code = "dept_code"; }
            case "major" -> { table = "base_major"; name = "major_name"; code = "major_code"; }
            case "direction" -> { table = "base_major_direction"; name = "direction_name"; code = "direction_code"; }
            case "grade" -> { table = "base_grade"; name = "grade_name"; code = "grade_year"; }
            case "class" -> { table = "base_class"; name = "class_name"; code = "class_code"; }
            case "term" -> { table = "base_term"; name = "term_code"; code = "academic_year"; }
            case "category" -> { table = "base_course_category"; name = "category_name"; code = "category_code"; }
            case "course" -> { table = "base_course"; name = "course_name"; code = "course_code"; }
            case "building" -> { table = "base_building"; name = "building_name"; code = "building_code"; }
            case "classroom" -> { table = "base_classroom"; name = "room_no"; code = "room_no"; }
            case "teacher" -> { table = "base_teacher"; name = "teacher_name"; code = "teacher_no"; }
            default -> throw new BizException(ErrorCode.BAD_REQUEST, "未知选项类型: " + type);
        }
        if (table.equals("base_classroom")) {
            return jdbcTemplate.queryForList("SELECT id, room_no AS name, CONCAT(building_id, '-', room_no) AS code FROM base_classroom WHERE deleted = 0 ORDER BY building_id, room_no");
        }
        return jdbcTemplate.queryForList("SELECT id, " + name + " AS name, " + code + " AS code FROM " + table
                + " WHERE " + extraWhere + " ORDER BY id");
    }

    public Map<String, Object> currentTerm() {
        List<Map<String, Object>> list = jdbcTemplate.queryForList(
                "SELECT id, term_code AS termCode, academic_year AS academicYear, term_no AS termNo, start_date AS startDate, end_date AS endDate, teaching_weeks AS teachingWeeks FROM base_term WHERE is_current = 1 AND deleted = 0 LIMIT 1");
        if (list.isEmpty()) {
            throw new BizException(ErrorCode.TERM_NOT_FOUND);
        }
        return list.get(0);
    }

    @Transactional
    public void setCurrentTerm(Long termId) {
        Map<String, Object> term = jdbcTemplate.queryForMap(
                "SELECT id, status FROM base_term WHERE id = ? AND deleted = 0", termId);
        if (((Number) term.get("status")).intValue() != 1) {
            throw new BizException(ErrorCode.TERM_DISABLED);
        }
        jdbcTemplate.update("UPDATE base_term SET is_current = 0 WHERE is_current = 1 AND deleted = 0");
        jdbcTemplate.update("UPDATE base_term SET is_current = 1 WHERE id = ? AND deleted = 0", termId);
    }

    @Transactional
    public Map<String, Object> generateCalendar(Long termId) {
        Map<String, Object> term = jdbcTemplate.queryForMap(
                "SELECT start_date, end_date FROM base_term WHERE id = ? AND deleted = 0", termId);
        LocalDate start = ((java.sql.Date) term.get("start_date")).toLocalDate();
        LocalDate end = ((java.sql.Date) term.get("end_date")).toLocalDate();
        if (end.isBefore(start)) {
            throw new BizException(ErrorCode.CALENDAR_RANGE);
        }
        jdbcTemplate.update("DELETE FROM base_calendar WHERE term_id = ?", termId);
        int weekNo = 1;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            int weekday = d.getDayOfWeek().getValue();
            String dayType = weekday >= 6 ? "WEEKEND" : "WORKDAY";
            jdbcTemplate.update("INSERT INTO base_calendar(term_id, calendar_date, week_no, weekday, day_type) VALUES (?,?,?,?,?)",
                    termId, java.sql.Date.valueOf(d), weekNo, weekday, dayType);
            if (weekday == 7) {
                weekNo++;
            }
        }
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM base_calendar WHERE term_id = ?", Long.class, termId);
        return Map.of("termId", termId, "days", count == null ? 0 : count);
    }

    @Transactional
    public void updateCalendar(Long termId, LocalDate date, String dayType, String remark) {
        int updated = jdbcTemplate.update(
                "UPDATE base_calendar SET day_type = ?, remark = ? WHERE term_id = ? AND calendar_date = ? AND deleted = 0",
                dayType, remark, termId, java.sql.Date.valueOf(date));
        if (updated == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "校历日期不存在，请先生成校历");
        }
    }

    private void beforeCreate(Resource r, Object entity) {
        if (r.name.equals("teachers")) {
            createTeacherAccount(entity);
        }
        if (r.name.equals("calendars")) {
            // 校历通过 generate 接口批量生成，这里保留单日新增能力。
            return;
        }
    }

    /** P2-02：新增教师时事务内创建登录账号，工号即用户名，初始密码 123456。 */
    private void createTeacherAccount(Object teacher) {
        String teacherNo = (String) getField(teacher, "teacherNo");
        Long exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user WHERE username = ? AND deleted = 0", Long.class, teacherNo);
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.TEACHER_ACCOUNT, "工号 " + teacherNo + " 已存在系统账号");
        }
        SysUser user = new SysUser();
        user.setUsername(teacherNo);
        user.setPassword(passwordEncoder.encode("123456"));
        user.setRealName((String) getField(teacher, "teacherName"));
        user.setUserType("TEACHER");
        user.setDeptId((Long) getField(teacher, "deptId"));
        user.setPhone((String) getField(teacher, "phone"));
        user.setEmail((String) getField(teacher, "email"));
        user.setGender((Integer) getField(teacher, "gender"));
        user.setStatus(1);
        user.setLoginFailCount(0);
        try {
            sysUserMapper.insert(user);
            Long roleId = jdbcTemplate.queryForObject(
                    "SELECT id FROM sys_role WHERE role_code = 'TEACHER' AND deleted = 0", Long.class);
            jdbcTemplate.update("INSERT INTO sys_user_role(user_id, role_id) VALUES (?,?)", user.getId(), roleId);
            setField(teacher, "userId", user.getId());
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.TEACHER_ACCOUNT, "教师账号或工号已存在");
        }
    }

    private void validateRequired(Resource r, Object entity) {
        for (String f : r.requiredFields) {
            Object v = getField(entity, f);
            if (v == null || (v instanceof String s && s.isBlank())) {
                throw new BizException(ErrorCode.BAD_REQUEST, r.label + "字段 " + f + " 不能为空");
            }
        }
    }

    private void validateRequiredForUpdate(Resource r, Object entity, Object old) {
        for (String f : r.requiredFields) {
            Object v = getField(entity, f);
            if (v == null) {
                Object oldValue = getField(old, f);
                if (oldValue == null) {
                    throw new BizException(ErrorCode.BAD_REQUEST, r.label + "字段 " + f + " 不能为空");
                }
            }
        }
    }

    private void checkUnique(Resource r, Object entity, Long excludeId) {
        for (List<String> group : r.uniqueGroups) {
            QueryWrapper<Object> qw = new QueryWrapper<>();
            for (String f : group) {
                Object v = getField(entity, f);
                if (v == null) {
                    qw = null;
                    break;
                }
                qw.eq(camelToSnake(f), v);
            }
            if (qw == null) {
                continue;
            }
            if (excludeId != null) {
                qw.ne("id", excludeId);
            }
            Long count = r.mapper.selectCount(qw);
            if (count != null && count > 0) {
                throw new BizException(ErrorCode.DUPLICATE, r.label + "编码/组合已存在");
            }
        }
    }

    private void checkForeignKeys(Resource r, Object entity) {
        for (Fk fk : r.fks) {
            Object value = getField(entity, fk.field);
            if (value == null) {
                continue;
            }
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM " + fk.table + " WHERE id = ? AND deleted = 0", Long.class, value);
            if (count == null || count == 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, r.label + "关联的 " + fk.table + " 不存在");
            }
        }
    }

    private void checkScopeOnWrite(Resource r, Object entity) {
        Long scopeDept = scopeService.scopeDeptIdFor(r.deptField);
        if (scopeDept == null) {
            return;
        }
        if (r.deptField == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "系部秘书只能维护本系数据");
        }
        Object deptId = getField(entity, r.deptField);
        if (deptId != null && !scopeDept.equals(((Number) deptId).longValue())) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能维护其他系部的数据");
        }
        setField(entity, r.deptField, scopeDept);
    }

    private void checkScope(Resource r, Object entity) {
        Long scopeDept = scopeService.scopeDeptIdFor(r.deptField);
        if (scopeDept == null || r.deptField == null) {
            return;
        }
        Object deptId = getField(entity, r.deptField);
        if (deptId != null && !scopeDept.equals(((Number) deptId).longValue())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问其他系部的数据");
        }
    }

    private Map<String, Object> toMap(Object entity) {
        @SuppressWarnings("unchecked")
        Map<String, Object> map = objectMapper.convertValue(entity, Map.class);
        map.remove("deleted");
        map.remove("createBy");
        map.remove("updateBy");
        return map;
    }

    private Resource resource(String name) {
        Resource r = resources.get(name);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "未知基础数据资源: " + name);
        }
        return r;
    }

    private static boolean fieldExists(Class<?> type, String name) {
        return hasField(type, name);
    }

    private static boolean hasField(Class<?> type, String name) {
        Class<?> c = type;
        while (c != null && c != Object.class) {
            try {
                c.getDeclaredField(name);
                return true;
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            }
        }
        return false;
    }

    private static Object getField(Object target, String name) {
        Class<?> c = target.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        // 资源元数据里的字段用下划线名（和数据库列一致），实体字段是驼峰，这里做一次兼容转换。
        if (name.contains("_")) {
            return getField(target, snakeToCamel(name));
        }
        return null;
    }

    private static void setField(Object target, String name, Object value) {
        Class<?> c = target.getClass();
        while (c != null && c != Object.class) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static String camelToSnake(String s) {
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (Character.isUpperCase(ch)) {
                sb.append('_').append(Character.toLowerCase(ch));
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static String snakeToCamel(String s) {
        StringBuilder sb = new StringBuilder();
        boolean upper = false;
        for (char ch : s.toCharArray()) {
            if (ch == '_') {
                upper = true;
            } else if (upper) {
                sb.append(Character.toUpperCase(ch));
                upper = false;
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    /** JSON 输出里 Long 被序列化成字符串，树形组装前统一转回 Long。 */
    private static Long asLong(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        String s = v.toString();
        return s.isBlank() ? null : Long.valueOf(s);
    }

    private record Resource(String name, String label, Class<? extends BaseEntity> type, BaseMapper mapper,
                            List<String> keywordFields, List<String> requiredFields,
                            List<List<String>> uniqueGroups, String deptField,
                            List<Ref> refs, List<Fk> fks) {
    }

    private record Ref(String table, String column, String message) {
    }

    private record Fk(String field, String table) {
    }
}