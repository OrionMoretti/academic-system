package com.fdzcxy.jwc.academic.minor.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fdzcxy.jwc.academic.minor.dto.MinorDtos;
import com.fdzcxy.jwc.academic.minor.entity.MinorProgram;
import com.fdzcxy.jwc.academic.minor.entity.MinorProgramCourse;
import com.fdzcxy.jwc.academic.minor.mapper.MinorProgramCourseMapper;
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
import java.util.Set;

/**
 * 辅修/微专业项目与培养计划课程服务。
 */
@Service
public class MinorProgramService {

    private static final Set<String> TYPES = Set.of("MINOR_DEGREE", "MINOR_MAJOR", "MICRO");

    private final MinorProgramMapper programMapper;
    private final MinorProgramCourseMapper courseMapper;
    private final MinorSupport support;
    private final JdbcTemplate jdbc;

    public MinorProgramService(MinorProgramMapper programMapper,
                               MinorProgramCourseMapper courseMapper,
                               MinorSupport support,
                               JdbcTemplate jdbc) {
        this.programMapper = programMapper;
        this.courseMapper = courseMapper;
        this.support = support;
        this.jdbc = jdbc;
    }

    /** 项目分页。 */
    public Map<String, Object> page(String keyword, String programType, String status,
                                    Integer pageNum, Integer pageSize) {
        StringBuilder where = new StringBuilder(" WHERE p.deleted = 0 ");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (p.program_code LIKE ? OR p.program_name LIKE ?) ");
            args.add("%" + keyword.trim() + "%");
            args.add("%" + keyword.trim() + "%");
        }
        if (programType != null && !programType.isBlank()) {
            where.append(" AND p.program_type = ? ");
            args.add(programType.trim());
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND p.status = ? ");
            args.add(status.trim());
        }
        String countSql = "SELECT COUNT(*) FROM minor_program p" + where;
        String dataSql = """
                SELECT p.id, p.program_code, p.program_name, p.program_type, p.dept_id,
                       p.required_credits, p.gpa_threshold, p.apply_start_time, p.apply_end_time,
                       p.study_duration_years, p.status, p.description, p.remark,
                       (SELECT COUNT(*) FROM minor_program_course c WHERE c.deleted = 0 AND c.program_id = p.id) AS course_count,
                       (SELECT COUNT(*) FROM minor_apply a WHERE a.deleted = 0 AND a.program_id = p.id AND a.status = 'APPROVED') AS approved_count
                FROM minor_program p
                """ + where + " ORDER BY p.id DESC";
        return support.page(countSql, dataSql, args, pageNum, pageSize);
    }

    /** 项目详情（含课程）。 */
    public Map<String, Object> detail(Long id) {
        MinorProgram program = require(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", program.getId());
        result.put("programCode", program.getProgramCode());
        result.put("programName", program.getProgramName());
        result.put("programType", program.getProgramType());
        result.put("deptId", program.getDeptId());
        result.put("requiredCredits", program.getRequiredCredits());
        result.put("gpaThreshold", program.getGpaThreshold());
        result.put("applyStartTime", program.getApplyStartTime());
        result.put("applyEndTime", program.getApplyEndTime());
        result.put("studyDurationYears", program.getStudyDurationYears());
        result.put("status", program.getStatus());
        result.put("description", program.getDescription());
        result.put("remark", program.getRemark());
        result.put("courses", courses(id));
        return result;
    }

    /** 项目课程（管理员/学生共用）。 */
    public List<Map<String, Object>> courses(Long programId) {
        require(programId);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT pc.id, pc.program_id, pc.course_id, pc.term_no, pc.credit, pc.assess_type,
                       pc.sort_no, pc.remark,
                       c.course_code, c.course_name, c.credit AS course_credit,
                       c.assess_type AS course_assess_type, c.status AS course_status
                FROM minor_program_course pc
                JOIN base_course c ON c.id = pc.course_id AND c.deleted = 0
                WHERE pc.deleted = 0 AND pc.program_id = ?
                ORDER BY pc.sort_no, pc.id
                """, programId);
        return rows.stream().map(MinorSupport::camel).toList();
    }

    /** 新建草稿。 */
    @Transactional
    public Long create(MinorDtos.ProgramSaveDTO dto) {
        validate(dto, null);
        MinorProgram program = new MinorProgram();
        fill(program, dto);
        program.setStatus("DRAFT");
        programMapper.insert(program);
        return program.getId();
    }

    /** 修改草稿。 */
    @Transactional
    public void update(Long id, MinorDtos.ProgramSaveDTO dto) {
        MinorProgram program = require(id);
        if (!"DRAFT".equals(program.getStatus())) {
            throw new BizException(ErrorCode.MINOR_PROGRAM_STATUS);
        }
        validate(dto, id);
        fill(program, dto);
        programMapper.updateById(program);
    }

    /** 删除草稿：已有申请则拒绝。 */
    @Transactional
    public void delete(Long id) {
        MinorProgram program = require(id);
        if (!"DRAFT".equals(program.getStatus())) {
            throw new BizException(ErrorCode.MINOR_PROGRAM_STATUS);
        }
        Long applyCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM minor_apply WHERE deleted = 0 AND program_id = ?", Long.class, id);
        if (applyCount != null && applyCount > 0) {
            throw new BizException(ErrorCode.MINOR_PROGRAM_DELETE_FORBIDDEN);
        }
        courseMapper.delete(new LambdaQueryWrapper<MinorProgramCourse>()
                .eq(MinorProgramCourse::getProgramId, id));
        programMapper.deleteById(id);
    }

    /** 发布：课程学分合计必须等于要求学分。 */
    @Transactional
    public void publish(Long id) {
        MinorProgram program = require(id);
        if (!"DRAFT".equals(program.getStatus())) {
            throw new BizException(ErrorCode.MINOR_PROGRAM_STATUS);
        }
        List<Map<String, Object>> courses = courses(id);
        if (courses.isEmpty()) {
            throw new BizException(ErrorCode.BIZ_RULE, "项目至少需要设置一门课程");
        }
        BigDecimal sum = BigDecimal.ZERO;
        Set<Long> courseIds = new java.util.HashSet<>();
        for (Map<String, Object> row : courses) {
            Long courseId = MinorSupport.asLong(row.get("courseId"));
            if (!courseIds.add(courseId)) {
                throw new BizException(ErrorCode.BIZ_RULE, "项目课程不能重复");
            }
            sum = sum.add(MinorSupport.decimal(row.get("credit")));
        }
        if (sum.compareTo(program.getRequiredCredits()) != 0) {
            throw new BizException(ErrorCode.BIZ_RULE,
                    "项目课程学分合计 " + sum.stripTrailingZeros().toPlainString()
                            + " 与要求学分 " + program.getRequiredCredits().stripTrailingZeros().toPlainString() + " 不一致");
        }
        program.setStatus("PUBLISHED");
        programMapper.updateById(program);
    }

    /** 关闭项目：不再接受新申请。 */
    @Transactional
    public void close(Long id) {
        MinorProgram program = require(id);
        if (!"PUBLISHED".equals(program.getStatus())) {
            throw new BizException(ErrorCode.MINOR_PROGRAM_STATUS);
        }
        program.setStatus("CLOSED");
        programMapper.updateById(program);
    }

    /** 项目下拉选项。 */
    public List<Map<String, Object>> options() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, program_code, program_name, program_type, required_credits
                FROM minor_program WHERE deleted = 0 AND status = 'PUBLISHED'
                ORDER BY program_type, id
                """);
        return rows.stream().map(MinorSupport::camel).toList();
    }

    /** 批量替换项目课程（仅草稿）。 */
    @Transactional
    public void saveCourses(Long id, MinorDtos.CourseSaveDTO dto) {
        MinorProgram program = require(id);
        if (!"DRAFT".equals(program.getStatus())) {
            throw new BizException(ErrorCode.MINOR_PROGRAM_STATUS);
        }
        BigDecimal sum = BigDecimal.ZERO;
        Set<Long> ids = new java.util.HashSet<>();
        for (MinorDtos.CourseItemDTO item : dto.getCourses()) {
            if (!ids.add(item.getCourseId())) {
                throw new BizException(ErrorCode.BIZ_RULE, "项目课程不能重复");
            }
            Long count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM base_course WHERE deleted = 0 AND status = 1 AND id = ?",
                    Long.class, item.getCourseId());
            if (count == null || count == 0) {
                throw new BizException(ErrorCode.COURSE_NOT_FOUND);
            }
            sum = sum.add(item.getCredit());
        }
        if (sum.compareTo(program.getRequiredCredits()) != 0) {
            throw new BizException(ErrorCode.BIZ_RULE,
                    "项目课程学分合计必须等于要求学分 " + program.getRequiredCredits().stripTrailingZeros().toPlainString());
        }
        courseMapper.delete(new LambdaQueryWrapper<MinorProgramCourse>()
                .eq(MinorProgramCourse::getProgramId, id));
        int sort = 1;
        for (MinorDtos.CourseItemDTO item : dto.getCourses()) {
            MinorProgramCourse course = new MinorProgramCourse();
            course.setProgramId(id);
            course.setCourseId(item.getCourseId());
            course.setTermNo(item.getTermNo());
            course.setCredit(item.getCredit());
            course.setAssessType(item.getAssessType());
            course.setSortNo(item.getSortNo() == null ? sort++ : item.getSortNo());
            course.setRemark(item.getRemark());
            courseMapper.insert(course);
        }
    }

    /** 按 ID 取项目，不存在抛 40434。 */
    public MinorProgram require(Long id) {
        MinorProgram program = programMapper.selectById(id);
        if (program == null) {
            throw new BizException(ErrorCode.MINOR_PROGRAM_NOT_FOUND);
        }
        return program;
    }

    /** 草稿项目课程校验：发布前可调用。 */
    public Map<String, Object> validateBeforePublish(Long id) {
        MinorProgram program = require(id);
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> courses = courses(id);
        BigDecimal sum = BigDecimal.ZERO;
        for (Map<String, Object> row : courses) {
            sum = sum.add(MinorSupport.decimal(row.get("credit")));
        }
        result.put("courseCount", courses.size());
        result.put("courseCredits", sum);
        result.put("requiredCredits", program.getRequiredCredits());
        result.put("valid", !courses.isEmpty() && sum.compareTo(program.getRequiredCredits()) == 0);
        return result;
    }

    private void fill(MinorProgram program, MinorDtos.ProgramSaveDTO dto) {
        program.setProgramCode(dto.getProgramCode().trim());
        program.setProgramName(dto.getProgramName().trim());
        program.setProgramType(dto.getProgramType().trim());
        program.setDeptId(dto.getDeptId());
        program.setRequiredCredits(dto.getRequiredCredits());
        program.setGpaThreshold(dto.getGpaThreshold());
        program.setApplyStartTime(MinorSupport.dateTime(dto.getApplyStartTime()));
        program.setApplyEndTime(MinorSupport.dateTime(dto.getApplyEndTime()));
        program.setStudyDurationYears(dto.getStudyDurationYears());
        program.setDescription(dto.getDescription());
        program.setRemark(dto.getRemark());
    }

    private void validate(MinorDtos.ProgramSaveDTO dto, Long excludeId) {
        if (!TYPES.contains(dto.getProgramType())) {
            throw new BizException(ErrorCode.BIZ_RULE, "项目类型必须为 MINOR_DEGREE/MINOR_MAJOR/MICRO");
        }
        if (dto.getRequiredCredits().multiply(BigDecimal.valueOf(2)).stripTrailingZeros().scale() > 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "要求学分必须是0.5的倍数");
        }
        if (dto.getGpaThreshold().compareTo(BigDecimal.ZERO) < 0
                || dto.getGpaThreshold().compareTo(BigDecimal.valueOf(5)) > 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "GPA门槛必须在0到5之间");
        }
        LocalDateTime start = MinorSupport.dateTime(dto.getApplyStartTime());
        LocalDateTime end = MinorSupport.dateTime(dto.getApplyEndTime());
        if (start == null || end == null || !start.isBefore(end)) {
            throw new BizException(ErrorCode.BIZ_RULE, "申请开始时间必须早于结束时间");
        }
        LambdaQueryWrapper<MinorProgram> wrapper = new LambdaQueryWrapper<MinorProgram>()
                .eq(MinorProgram::getProgramCode, dto.getProgramCode().trim());
        if (excludeId != null) {
            wrapper.ne(MinorProgram::getId, excludeId);
        }
        if (programMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.BIZ_RULE, "项目代码已存在");
        }
        Long dept = jdbc.queryForObject("SELECT COUNT(*) FROM sys_dept WHERE deleted = 0 AND id = ?",
                Long.class, dto.getDeptId());
        if (dept == null || dept == 0) {
            throw new BizException(ErrorCode.DEPT_NOT_FOUND);
        }
    }
}