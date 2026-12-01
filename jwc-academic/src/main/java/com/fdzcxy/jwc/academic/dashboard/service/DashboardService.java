package com.fdzcxy.jwc.academic.dashboard.service;

import com.fdzcxy.jwc.academic.dashboard.support.DashboardSupport;
import com.fdzcxy.jwc.academic.dashboard.vo.DashboardVos;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模块 13 数据看板服务。
 *
 * <p>看板查询是典型的只读报表：一次请求要跨 5~8 张表聚合，且不同角色要附加不同的数据范围。
 * 因此这里使用 {@link JdbcTemplate} 直接执行白名单 SQL，而不是为每个图表写一个 Mapper 方法。
 * 所有可空条件都通过预编译参数传入，SQL 片段本身是固定字符串，不接受前端拼接。</p>
 *
 * <p>数据权限：超级管理员/教务管理员看全量；系部教学秘书看本系；学生只看本人；
 * 教师看自己任课教学班的成绩与人数。</p>
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final JdbcTemplate jdbc;
    private final DashboardSupport support;

    /** 数据范围：deptId/studentId/teacherId 三者最多有一个非空。 */
    private record Scope(Long deptId, Long studentId, Long teacherId) {
    }

    // ==================== 管理端 ====================

    public DashboardVos.StatVO adminStats() {
        Scope scope = adminScope();
        List<Object> args = new ArrayList<>();
        DashboardVos.StatVO vo = new DashboardVos.StatVO();

        StringBuilder studentWhere = new StringBuilder(" WHERE s.deleted = 0 AND s.study_status = 'ENROLLED'");
        appendStudentScope("s", scope, args, studentWhere);
        vo.setTotalStudents(count("SELECT COUNT(*) FROM base_student s" + studentWhere, args));

        args.clear();
        StringBuilder teacherWhere = new StringBuilder(" WHERE t.deleted = 0 AND t.status = 1");
        if (scope.deptId() != null) {
            teacherWhere.append(" AND t.dept_id = ?");
            args.add(scope.deptId());
        }
        vo.setTotalTeachers(count("SELECT COUNT(*) FROM base_teacher t" + teacherWhere, args));

        args.clear();
        StringBuilder courseWhere = new StringBuilder(" WHERE c.deleted = 0 AND c.status = 1");
        if (scope.deptId() != null) {
            courseWhere.append(" AND c.dept_id = ?");
            args.add(scope.deptId());
        }
        vo.setTotalCourses(count("SELECT COUNT(*) FROM base_course c" + courseWhere, args));

        args.clear();
        StringBuilder classWhere = new StringBuilder(" WHERE tc.deleted = 0 AND tc.status = 'OPEN'");
        if (scope.deptId() != null) {
            classWhere.append(" AND tc.dept_id = ?");
            args.add(scope.deptId());
        }
        vo.setTotalClasses(count("SELECT COUNT(*) FROM teach_class tc" + classWhere, args));

        args.clear();
        StringBuilder taskWhere = new StringBuilder(" WHERE w.deleted = 0 AND w.status = 'PENDING'");
        if (scope.deptId() != null) {
            taskWhere.append(" AND (w.assignee_dept_id = ? OR EXISTS (SELECT 1 FROM sys_user u "
                    + "WHERE u.id = w.assignee_id AND u.dept_id = ?))");
            args.add(scope.deptId());
            args.add(scope.deptId());
        }
        vo.setPendingApplications(count("SELECT COUNT(*) FROM wf_task w" + taskWhere, args));

        args.clear();
        StringBuilder warnWhere = new StringBuilder(" WHERE wr.deleted = 0 AND wr.status = 'ACTIVE'");
        String warnFrom = " FROM warn_record wr JOIN base_student s ON s.id = wr.student_id";
        appendStudentScope("s", scope, args, warnWhere);
        vo.setActiveWarnings(count("SELECT COUNT(*)" + warnFrom + warnWhere, args));
        return vo;
    }

    public List<DashboardVos.HeatVO> selectionHeat(int limit) {
        Scope scope = adminScope();
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE tc.deleted = 0 AND tc.status = 'OPEN' AND c.deleted = 0");
        if (scope.deptId() != null) {
            where.append(" AND tc.dept_id = ?");
            args.add(scope.deptId());
        }
        String sql = "SELECT tc.id, tc.class_code, tc.class_name, c.course_name, tc.capacity, "
                + "(SELECT COUNT(*) FROM enroll_selection e WHERE e.class_id = tc.id "
                + " AND e.status = 'SELECTED' AND e.deleted = 0) AS selected_count "
                + "FROM teach_class tc JOIN base_course c ON c.id = tc.course_id"
                + where + " ORDER BY selected_count DESC, tc.id ASC LIMIT ?";
        args.add(Math.max(1, Math.min(limit, 30)));
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args.toArray());
        List<DashboardVos.HeatVO> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            DashboardVos.HeatVO vo = new DashboardVos.HeatVO();
            vo.setClassId(asLong(row.get("id")));
            vo.setClassCode(asString(row.get("class_code")));
            vo.setClassName(asString(row.get("class_name")));
            vo.setCourseName(asString(row.get("course_name")));
            vo.setCapacity(asLong(row.get("capacity")));
            vo.setSelectedCount(asLong(row.get("selected_count")));
            vo.setRate(rate(vo.getSelectedCount(), vo.getCapacity()));
            out.add(vo);
        }
        return out;
    }

    public List<DashboardVos.BucketVO> gradeDistribution() {
        Scope scope = adminScope();
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE gr.deleted = 0 AND gr.status = 'PUBLISHED' "
                + " AND gr.is_effective = 1 AND gr.total_score IS NOT NULL");
        String from = " FROM grade_record gr";
        if (scope.deptId() != null || scope.studentId() != null) {
            from += " JOIN base_student s ON s.id = gr.student_id";
        }
        appendGradeScope("s", scope, args, where);
        String sql = "SELECT CASE WHEN gr.total_score >= 90 THEN '90-100' "
                + "WHEN gr.total_score >= 80 THEN '80-89' "
                + "WHEN gr.total_score >= 70 THEN '70-79' "
                + "WHEN gr.total_score >= 60 THEN '60-69' ELSE '0-59' END AS label, "
                + "COUNT(*) AS cnt" + from + where + " GROUP BY label";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args.toArray());
        Map<String, Long> map = new LinkedHashMap<>();
        map.put("0-59", 0L);
        map.put("60-69", 0L);
        map.put("70-79", 0L);
        map.put("80-89", 0L);
        map.put("90-100", 0L);
        for (Map<String, Object> row : rows) {
            map.put(asString(row.get("label")), asLong(row.get("cnt")));
        }
        return buckets(map);
    }

    public List<DashboardVos.BucketVO> gpaDistribution() {
        Scope scope = adminScope();
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE g.deleted = 0 AND g.stat_type = 'CUMULATIVE' "
                + " AND g.gpa IS NOT NULL");
        String from = " FROM stu_gpa_snapshot g";
        if (scope.deptId() != null || scope.studentId() != null) {
            from += " JOIN base_student s ON s.id = g.student_id";
        }
        appendStudentScope("s", scope, args, where);
        List<BigDecimal> values = jdbc.queryForList("SELECT g.gpa" + from + where,
                BigDecimal.class, args.toArray());
        long[] counts = new long[6];
        for (BigDecimal gpa : values) {
            if (gpa == null) {
                continue;
            }
            double v = gpa.doubleValue();
            if (v < 2.0) {
                counts[0]++;
            } else if (v < 2.5) {
                counts[1]++;
            } else if (v < 3.0) {
                counts[2]++;
            } else if (v < 3.5) {
                counts[3]++;
            } else if (v < 4.0) {
                counts[4]++;
            } else {
                counts[5]++;
            }
        }
        Map<String, Long> map = new LinkedHashMap<>();
        map.put("0-2.0", counts[0]);
        map.put("2.0-2.5", counts[1]);
        map.put("2.5-3.0", counts[2]);
        map.put("3.0-3.5", counts[3]);
        map.put("3.5-4.0", counts[4]);
        map.put("4.0以上", counts[5]);
        return buckets(map);
    }

    public List<DashboardVos.TrendVO> retakeTrend() {
        Scope scope = adminScope();
        List<Object> args = new ArrayList<>();
        StringBuilder sub = new StringBuilder("SELECT COUNT(*) FROM grade_record gr");
        StringBuilder subWhere = new StringBuilder(" WHERE gr.term_id = t.id AND gr.deleted = 0 "
                + " AND gr.status = 'PUBLISHED' AND gr.is_effective = 1 "
                + " AND gr.record_type IN ('RETAKE','SCORE_RETAKE')");
        if (scope.deptId() != null || scope.studentId() != null) {
            sub.append(" JOIN base_student s ON s.id = gr.student_id");
        }
        appendStudentScope("s", scope, args, subWhere);
        String sql = "SELECT t.term_code, (" + sub + subWhere + ") AS cnt "
                + "FROM base_term t WHERE t.deleted = 0 ORDER BY t.start_date DESC LIMIT 8";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, args.toArray());
        List<DashboardVos.TrendVO> out = new ArrayList<>();
        for (int i = rows.size() - 1; i >= 0; i--) {
            Map<String, Object> row = rows.get(i);
            out.add(new DashboardVos.TrendVO(asString(row.get("term_code")),
                    asLong(row.get("cnt"))));
        }
        return out;
    }

    public DashboardVos.WarningSummaryVO warningSummary() {
        Scope scope = adminScope();
        DashboardVos.WarningSummaryVO vo = new DashboardVos.WarningSummaryVO();
        vo.setByLevel(groupWarnings("wr.level", scope));
        vo.setByType(groupWarnings("wr.warn_type", scope));
        long total = 0;
        for (DashboardVos.BucketVO bucket : vo.getByLevel()) {
            total += bucket.getCount();
        }
        vo.setTotal(total);

        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE wr.deleted = 0 AND wr.status = 'ACTIVE'");
        appendStudentScope("s", scope, args, where);
        String sql = "SELECT wr.id, s.student_no, s.student_name, wr.warn_type, wr.level, wr.status, "
                + "wr.academic_year, t.term_code, wr.gpa, wr.failed_credits, wr.ratio, wr.create_time "
                + "FROM warn_record wr JOIN base_student s ON s.id = wr.student_id "
                + "LEFT JOIN base_term t ON t.id = wr.term_id" + where
                + " ORDER BY wr.create_time DESC LIMIT 10";
        for (Map<String, Object> row : jdbc.queryForList(sql, args.toArray())) {
            DashboardVos.WarningItemVO item = new DashboardVos.WarningItemVO();
            item.setId(asLong(row.get("id")));
            item.setStudentNo(asString(row.get("student_no")));
            item.setStudentName(asString(row.get("student_name")));
            item.setWarnType(asString(row.get("warn_type")));
            item.setLevel(asString(row.get("level")));
            item.setStatus(asString(row.get("status")));
            item.setAcademicYear(asString(row.get("academic_year")));
            item.setTermName(asString(row.get("term_code")));
            item.setGpa(asDecimal(row.get("gpa")));
            item.setFailedCredits(asDecimal(row.get("failed_credits")));
            item.setRatio(asDecimal(row.get("ratio")));
            item.setCreateTime(asDateTime(row.get("create_time")));
            vo.getRecent().add(item);
        }
        return vo;
    }

    public DashboardVos.PassRateVO passRate() {
        Scope scope = adminScope();
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE gr.deleted = 0 AND gr.status = 'PUBLISHED' "
                + " AND gr.is_effective = 1 AND gr.total_score IS NOT NULL");
        String from = " FROM grade_record gr";
        if (scope.deptId() != null || scope.studentId() != null) {
            from += " JOIN base_student s ON s.id = gr.student_id";
        }
        appendGradeScope("s", scope, args, where);
        String sql = "SELECT COALESCE(SUM(x.total), 0) AS total, COALESCE(SUM(x.passed), 0) AS passed FROM ("
                + "SELECT gr.course_id, gr.term_id, COUNT(*) AS total, "
                + "SUM(CASE WHEN gr.is_pass = 1 THEN 1 ELSE 0 END) AS passed"
                + from + where + " GROUP BY gr.course_id, gr.term_id) x";
        Map<String, Object> row = jdbc.queryForMap(sql, args.toArray());
        DashboardVos.PassRateVO vo = new DashboardVos.PassRateVO();
        vo.setTotal(asLong(row.get("total")));
        vo.setPassed(asLong(row.get("passed")));
        vo.setRate(vo.getTotal() == 0 ? ZERO
                : BigDecimal.valueOf(vo.getPassed() * 100.0 / vo.getTotal())
                .setScale(2, RoundingMode.HALF_UP));
        return vo;
    }

    public List<DashboardVos.CreditCategoryVO> creditStructure() {
        Scope scope = adminScope();
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE gr.deleted = 0 AND gr.status = 'PUBLISHED' "
                + " AND gr.is_effective = 1 AND gr.is_pass = 1 AND gr.credit IS NOT NULL");
        String from = " FROM grade_record gr JOIN base_course c ON c.id = gr.course_id";
        if (scope.deptId() != null || scope.studentId() != null) {
            from += " JOIN base_student s ON s.id = gr.student_id";
        }
        appendGradeScope("s", scope, args, where);
        String sumSql = "SELECT c.category_id AS category_id, COALESCE(SUM(gr.credit), 0) AS earned"
                + from + where + " GROUP BY c.category_id";
        Map<Long, BigDecimal> earnedMap = new LinkedHashMap<>();
        for (Map<String, Object> row : jdbc.queryForList(sumSql, args.toArray())) {
            earnedMap.put(asLong(row.get("category_id")), asDecimal(row.get("earned")));
        }
        // 先取末级课程类别，保证没有成绩的类别也出现在图表里（0 学分），避免看板只显示 3 类。
        String categorySql = "SELECT cc.id, cc.category_name FROM base_course_category cc "
                + "WHERE cc.deleted = 0 AND cc.status = 1 AND NOT EXISTS ("
                + "SELECT 1 FROM base_course_category child WHERE child.parent_id = cc.id AND child.deleted = 0) "
                + "ORDER BY cc.sort_no, cc.id";
        List<DashboardVos.CreditCategoryVO> out = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(categorySql)) {
            DashboardVos.CreditCategoryVO vo = new DashboardVos.CreditCategoryVO();
            Long categoryId = asLong(row.get("id"));
            vo.setCategoryId(categoryId);
            vo.setCategoryName(asString(row.get("category_name")));
            vo.setEarnedCredits(earnedMap.getOrDefault(categoryId, ZERO));
            out.add(vo);
        }
        return out;
    }

    // ==================== 师生端 ====================

    public DashboardVos.PortalOverviewVO portalOverview() {
        if (support.isTeacher()) {
            return teacherOverview();
        }
        return studentOverview();
    }

    public List<DashboardVos.GpaPointVO> portalGpaTrend() {
        if (!support.isStudent()) {
            return List.of();
        }
        Long studentId = support.studentId();
        if (studentId == null) {
            return List.of();
        }
        String sql = "SELECT t.term_code, g.gpa FROM stu_gpa_snapshot g "
                + "JOIN base_term t ON t.id = g.term_id "
                + "WHERE g.student_id = ? AND g.stat_type = 'TERM' AND g.deleted = 0 AND g.gpa IS NOT NULL "
                + "ORDER BY t.start_date";
        List<DashboardVos.GpaPointVO> out = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(sql, studentId)) {
            out.add(new DashboardVos.GpaPointVO(asString(row.get("term_code")),
                    asDecimal(row.get("gpa"))));
        }
        return out;
    }

    public List<DashboardVos.BucketVO> portalGradeDistribution() {
        Scope scope = portalScope();
        if (scope == null) {
            return List.of();
        }
        return gradeDistribution(scope);
    }

    public List<DashboardVos.CreditCategoryVO> portalCredits() {
        if (!support.isStudent()) {
            return List.of();
        }
        Long studentId = support.studentId();
        if (studentId == null) {
            return List.of();
        }
        List<DashboardVos.CreditCategoryVO> out = new ArrayList<>();
        String sql = "SELECT cc.id, cc.category_name, l.earned_credits, l.required_credits "
                + "FROM stu_credit_ledger l JOIN base_course_category cc ON cc.id = l.category_id "
                + "WHERE l.student_id = ? AND l.deleted = 0 ORDER BY cc.sort_no, cc.id";
        for (Map<String, Object> row : jdbc.queryForList(sql, studentId)) {
            DashboardVos.CreditCategoryVO vo = new DashboardVos.CreditCategoryVO();
            vo.setCategoryId(asLong(row.get("id")));
            vo.setCategoryName(asString(row.get("category_name")));
            vo.setEarnedCredits(asDecimal(row.get("earned_credits")));
            vo.setRequiredCredits(asDecimal(row.get("required_credits")));
            out.add(vo);
        }
        if (!out.isEmpty()) {
            return out;
        }
        // 账本尚未重建时，退化为按已通过成绩汇总，保证看板不空白。
        String fallback = "SELECT cc.id, cc.category_name, COALESCE(SUM(gr.credit), 0) AS earned "
                + "FROM grade_record gr JOIN base_course c ON c.id = gr.course_id "
                + "JOIN base_course_category cc ON cc.id = c.category_id "
                + "WHERE gr.student_id = ? AND gr.deleted = 0 AND gr.status = 'PUBLISHED' "
                + "AND gr.is_effective = 1 AND gr.is_pass = 1 "
                + "GROUP BY cc.id, cc.category_name, cc.sort_no ORDER BY cc.sort_no";
        for (Map<String, Object> row : jdbc.queryForList(fallback, studentId)) {
            DashboardVos.CreditCategoryVO vo = new DashboardVos.CreditCategoryVO();
            vo.setCategoryId(asLong(row.get("id")));
            vo.setCategoryName(asString(row.get("category_name")));
            vo.setEarnedCredits(asDecimal(row.get("earned")));
            out.add(vo);
        }
        return out;
    }

    public DashboardVos.WarningSummaryVO portalWarnings() {
        if (!support.isStudent()) {
            return new DashboardVos.WarningSummaryVO();
        }
        Long studentId = support.studentId();
        if (studentId == null) {
            return new DashboardVos.WarningSummaryVO();
        }
        Scope scope = new Scope(null, studentId, null);
        DashboardVos.WarningSummaryVO vo = new DashboardVos.WarningSummaryVO();
        vo.setByLevel(groupWarnings("wr.level", scope));
        vo.setByType(groupWarnings("wr.warn_type", scope));
        long total = 0;
        for (DashboardVos.BucketVO bucket : vo.getByLevel()) {
            total += bucket.getCount();
        }
        vo.setTotal(total);
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE wr.deleted = 0 AND wr.student_id = ?");
        args.add(studentId);
        String sql = "SELECT wr.id, wr.warn_type, wr.level, wr.status, wr.academic_year, t.term_code, "
                + "wr.gpa, wr.failed_credits, wr.ratio, wr.create_time "
                + "FROM warn_record wr LEFT JOIN base_term t ON t.id = wr.term_id" + where
                + " ORDER BY wr.create_time DESC LIMIT 10";
        for (Map<String, Object> row : jdbc.queryForList(sql, args.toArray())) {
            DashboardVos.WarningItemVO item = new DashboardVos.WarningItemVO();
            item.setId(asLong(row.get("id")));
            item.setWarnType(asString(row.get("warn_type")));
            item.setLevel(asString(row.get("level")));
            item.setStatus(asString(row.get("status")));
            item.setAcademicYear(asString(row.get("academic_year")));
            item.setTermName(asString(row.get("term_code")));
            item.setGpa(asDecimal(row.get("gpa")));
            item.setFailedCredits(asDecimal(row.get("failed_credits")));
            item.setRatio(asDecimal(row.get("ratio")));
            item.setCreateTime(asDateTime(row.get("create_time")));
            vo.getRecent().add(item);
        }
        return vo;
    }

    // ==================== 内部实现 ====================

    private DashboardVos.PortalOverviewVO studentOverview() {
        Long studentId = support.studentId();
        if (studentId == null) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        DashboardVos.PortalOverviewVO vo = new DashboardVos.PortalOverviewVO();
        vo.setUserType("STUDENT");
        vo.setCurrentTermName(support.currentTermName());
        List<BigDecimal> gpa = jdbc.queryForList("SELECT gpa FROM stu_gpa_snapshot "
                + "WHERE student_id = ? AND stat_type = 'CUMULATIVE' AND deleted = 0 "
                + "ORDER BY calc_time DESC LIMIT 1", BigDecimal.class, studentId);
        vo.setGpa(gpa.isEmpty() ? null : gpa.get(0));

        Map<String, Object> ledger = jdbc.queryForMap("SELECT COALESCE(SUM(earned_credits), 0) AS earned, "
                + "COALESCE(SUM(studying_credits), 0) AS studying, "
                + "COALESCE(SUM(recognized_credits), 0) AS recognized, "
                + "COALESCE(SUM(gap_credits), 0) AS gap "
                + "FROM stu_credit_ledger WHERE student_id = ? AND deleted = 0", studentId);
        BigDecimal earned = asDecimal(ledger.get("earned"));
        BigDecimal studying = asDecimal(ledger.get("studying"));
        BigDecimal recognized = asDecimal(ledger.get("recognized"));
        BigDecimal gap = asDecimal(ledger.get("gap"));
        if (earned.compareTo(ZERO) == 0 && studying.compareTo(ZERO) == 0) {
            // 账本空时用成绩/选课/毕业学分现算，避免新学生看板全 0。
            BigDecimal passCredits = asDecimal(jdbc.queryForObject("SELECT COALESCE(SUM(credit), 0) "
                    + "FROM grade_record WHERE student_id = ? AND status = 'PUBLISHED' "
                    + "AND is_effective = 1 AND is_pass = 1 AND deleted = 0", BigDecimal.class, studentId));
            BigDecimal currentCredits = asDecimal(jdbc.queryForObject("SELECT COALESCE(SUM(e.credits), 0) "
                    + "FROM enroll_selection e JOIN base_term t ON t.id = e.term_id "
                    + "WHERE e.student_id = ? AND e.status = 'SELECTED' AND e.deleted = 0 "
                    + "AND t.is_current = 1", BigDecimal.class, studentId));
            BigDecimal graduation = asDecimal(jdbc.queryForObject("SELECT COALESCE(m.graduation_credits, 0) "
                    + "FROM base_student s JOIN base_major m ON m.id = s.major_id "
                    + "WHERE s.id = ? AND s.deleted = 0", BigDecimal.class, studentId));
            earned = passCredits;
            studying = currentCredits;
            recognized = ZERO;
            gap = graduation.subtract(earned).subtract(recognized).max(ZERO);
        }
        vo.setEarnedCredits(earned);
        vo.setStudyingCredits(studying);
        vo.setRecognizedCredits(recognized);
        vo.setGapCredits(gap);
        Long warnings = jdbc.queryForObject("SELECT COUNT(*) FROM warn_record "
                + "WHERE student_id = ? AND status = 'ACTIVE' AND deleted = 0", Long.class, studentId);
        vo.setActiveWarnings(warnings == null ? 0L : warnings);
        return vo;
    }

    private DashboardVos.PortalOverviewVO teacherOverview() {
        Long teacherId = support.teacherId();
        if (teacherId == null) {
            throw new BizException(ErrorCode.TEACHER_NOT_FOUND);
        }
        DashboardVos.PortalOverviewVO vo = new DashboardVos.PortalOverviewVO();
        vo.setUserType("TEACHER");
        vo.setCurrentTermName(support.currentTermName());
        Long termId = support.currentTermId();
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE tc.deleted = 0 AND tc.status = 'OPEN'");
        if (termId != null) {
            where.append(" AND tc.term_id = ?");
            args.add(termId);
        }
        String teacherScope = " AND (tc.main_teacher_id = ? OR EXISTS (SELECT 1 FROM teach_class_teacher tct "
                + "WHERE tct.class_id = tc.id AND tct.teacher_id = ? AND tct.deleted = 0))";
        args.add(teacherId);
        args.add(teacherId);
        Long classes = jdbc.queryForObject("SELECT COUNT(*) FROM teach_class tc" + where + teacherScope,
                Long.class, args.toArray());
        vo.setClassCount(classes == null ? 0L : classes);
        String studentSql = "SELECT COUNT(DISTINCT e.student_id) FROM teach_class tc "
                + "JOIN enroll_selection e ON e.class_id = tc.id AND e.status = 'SELECTED' AND e.deleted = 0"
                + where + teacherScope;
        Long students = jdbc.queryForObject(studentSql, Long.class, args.toArray());
        vo.setStudentCount(students == null ? 0L : students);
        StringBuilder hourWhere = new StringBuilder(" WHERE tc.deleted = 0 AND tc.status = 'OPEN'");
        List<Object> hourArgs = new ArrayList<>();
        hourArgs.add(teacherId);
        if (termId != null) {
            hourWhere.append(" AND tc.term_id = ?");
            hourArgs.add(termId);
        }
        hourArgs.add(teacherId);
        String hourSql = "SELECT COALESCE(SUM(COALESCE(tct.teach_hours, tc.total_hours)), 0) "
                + "FROM teach_class tc LEFT JOIN teach_class_teacher tct "
                + "ON tct.class_id = tc.id AND tct.teacher_id = ? AND tct.deleted = 0" + hourWhere
                + " AND (tc.main_teacher_id = ? OR tct.id IS NOT NULL)";
        BigDecimal hours = asDecimal(jdbc.queryForObject(hourSql, BigDecimal.class, hourArgs.toArray()));
        vo.setTotalHours(hours);
        return vo;
    }

    private Scope adminScope() {
        if (support.isSecretary() && !support.isAdmin()) {
            return new Scope(support.deptId(), null, null);
        }
        return new Scope(null, null, null);
    }

    private Scope portalScope() {
        if (support.isTeacher()) {
            return new Scope(null, null, support.teacherId());
        }
        return new Scope(null, support.studentId(), null);
    }

    private List<DashboardVos.BucketVO> gradeDistribution(Scope scope) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE gr.deleted = 0 AND gr.status = 'PUBLISHED' "
                + " AND gr.is_effective = 1 AND gr.total_score IS NOT NULL");
        String from = " FROM grade_record gr";
        if (scope.deptId() != null || scope.studentId() != null) {
            from += " JOIN base_student s ON s.id = gr.student_id";
        }
        appendGradeScope("s", scope, args, where);
        String sql = "SELECT CASE WHEN gr.total_score >= 90 THEN '90-100' "
                + "WHEN gr.total_score >= 80 THEN '80-89' "
                + "WHEN gr.total_score >= 70 THEN '70-79' "
                + "WHEN gr.total_score >= 60 THEN '60-69' ELSE '0-59' END AS label, COUNT(*) AS cnt"
                + from + where + " GROUP BY label";
        Map<String, Long> map = new LinkedHashMap<>();
        map.put("0-59", 0L);
        map.put("60-69", 0L);
        map.put("70-79", 0L);
        map.put("80-89", 0L);
        map.put("90-100", 0L);
        for (Map<String, Object> row : jdbc.queryForList(sql, args.toArray())) {
            map.put(asString(row.get("label")), asLong(row.get("cnt")));
        }
        return buckets(map);
    }

    private List<DashboardVos.BucketVO> groupWarnings(String column, Scope scope) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE wr.deleted = 0 AND wr.status = 'ACTIVE'");
        appendStudentScope("s", scope, args, where);
        String sql = "SELECT " + column + " AS label, COUNT(*) AS cnt FROM warn_record wr "
                + "JOIN base_student s ON s.id = wr.student_id" + where + " GROUP BY " + column;
        Map<String, Long> map = new LinkedHashMap<>();
        for (Map<String, Object> row : jdbc.queryForList(sql, args.toArray())) {
            map.put(asString(row.get("label")), asLong(row.get("cnt")));
        }
        return buckets(map);
    }

    private void appendStudentScope(String alias, Scope scope, List<Object> args, StringBuilder where) {
        if (scope.deptId() != null) {
            where.append(" AND ").append(alias).append(".dept_id = ?");
            args.add(scope.deptId());
        }
        if (scope.studentId() != null) {
            where.append(" AND ").append(alias).append(".id = ?");
            args.add(scope.studentId());
        }
    }

    private void appendGradeScope(String studentAlias, Scope scope, List<Object> args, StringBuilder where) {
        if (scope.deptId() != null) {
            where.append(" AND ").append(studentAlias).append(".dept_id = ?");
            args.add(scope.deptId());
        }
        if (scope.studentId() != null) {
            where.append(" AND ").append(studentAlias).append(".id = ?");
            args.add(scope.studentId());
        }
        if (scope.teacherId() != null) {
            where.append(" AND EXISTS (SELECT 1 FROM teach_class tc WHERE tc.id = gr.class_id "
                    + "AND (tc.main_teacher_id = ? OR EXISTS (SELECT 1 FROM teach_class_teacher tct "
                    + "WHERE tct.class_id = tc.id AND tct.teacher_id = ? AND tct.deleted = 0)))");
            args.add(scope.teacherId());
            args.add(scope.teacherId());
        }
    }

    private List<DashboardVos.BucketVO> buckets(Map<String, Long> map) {
        long total = 0;
        for (Long count : map.values()) {
            total += count == null ? 0 : count;
        }
        List<DashboardVos.BucketVO> out = new ArrayList<>();
        for (Map.Entry<String, Long> entry : map.entrySet()) {
            long count = entry.getValue() == null ? 0 : entry.getValue();
            BigDecimal ratio = total == 0 ? ZERO
                    : BigDecimal.valueOf(count * 100.0 / total).setScale(1, RoundingMode.HALF_UP);
            out.add(new DashboardVos.BucketVO(entry.getKey(), count, ratio));
        }
        return out;
    }

    private long count(String sql, List<Object> args) {
        Long value = jdbc.queryForObject(sql, Long.class, args.toArray());
        return value == null ? 0L : value;
    }

    private BigDecimal rate(Long numerator, Long denominator) {
        if (numerator == null || denominator == null || denominator == 0) {
            return ZERO;
        }
        return BigDecimal.valueOf(numerator * 100.0 / denominator).setScale(1, RoundingMode.HALF_UP);
    }

    private Long asLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private BigDecimal asDecimal(Object value) {
        if (value == null) {
            return ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException e) {
            return ZERO;
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private java.time.LocalDateTime asDateTime(Object value) {
        if (value instanceof java.time.LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        return null;
    }
}