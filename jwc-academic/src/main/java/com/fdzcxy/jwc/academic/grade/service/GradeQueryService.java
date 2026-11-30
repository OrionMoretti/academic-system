package com.fdzcxy.jwc.academic.grade.service;

import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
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
 * 成绩查询：学生成绩、成绩单、平时成绩、统计与导出。
 */
@Service
@RequiredArgsConstructor
public class GradeQueryService {

    private final JdbcTemplate jdbc;
    private final GradeSupport support;

    public List<Map<String, Object>> myGrades(Long studentId, Long termId, String courseType) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT g.id,g.term_id termId,t.term_code termName,co.course_code courseCode,"
                        + "co.course_name courseName,co.course_type courseType,co.credit,g.total_score totalScore,"
                        + "g.archive_score archiveScore,g.grade_point gradePoint,g.level_result levelResult,"
                        + "g.score_mode scoreMode,g.record_type recordType,g.attempt_no attemptNo,"
                        + "g.is_pass isPass,g.exam_status examStatus,g.midterm_absent midtermAbsent,"
                        + "g.archive_remark archiveRemark,tc.class_code classCode "
                        + "FROM grade_record g JOIN base_course co ON co.id=g.course_id "
                        + "JOIN base_term t ON t.id=g.term_id LEFT JOIN teach_class tc ON tc.id=g.class_id "
                        + "WHERE g.deleted=0 AND g.status='PUBLISHED' AND g.is_effective=1 AND g.student_id=? ");
        args.add(studentId);
        if (termId != null) {
            sql.append("AND g.term_id=? ");
            args.add(termId);
        }
        if (courseType != null && !courseType.isBlank()) {
            sql.append("AND co.course_type=? ");
            args.add(courseType);
        }
        sql.append("ORDER BY g.term_id,co.course_code");
        return support.list(sql.toString(), args.toArray());
    }

    public Map<String, Object> transcript(Long studentId) {
        Map<String, Object> student = support.student(studentId);
        List<Map<String, Object>> grades = myGrades(studentId, null, null);
        Map<Long, Map<String, Object>> terms = new LinkedHashMap<>();
        for (Map<String, Object> g : grades) {
            Long termId = support.asLong(g.get("termId"), 0);
            Map<String, Object> term = terms.computeIfAbsent(termId, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("termId", termId);
                m.put("termName", g.get("termName"));
                m.put("courses", new ArrayList<Map<String, Object>>());
                return m;
            });
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> courses = (List<Map<String, Object>>) term.get("courses");
            courses.add(g);
        }
        Map<String, Object> gpa = liveGpa(studentId, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("student", student);
        result.put("terms", new ArrayList<>(terms.values()));
        result.put("cumulativeGpa", gpa.get("gpa"));
        result.put("totalCredits", gpa.get("credits"));
        result.put("totalGradePoints", gpa.get("gradePoints"));
        return result;
    }

    public List<Map<String, Object>> componentScores(Long studentId) {
        return support.list(
                "SELECT gcs.id,gcs.class_id classId,tc.class_code classCode,co.course_name courseName,"
                        + "t.term_code termName,gcs.component_type componentType,gcs.score,gcs.remark "
                        + "FROM grade_component_score gcs JOIN teach_class tc ON tc.id=gcs.class_id "
                        + "JOIN base_course co ON co.id=tc.course_id JOIN base_term t ON t.id=tc.term_id "
                        + "WHERE gcs.deleted=0 AND gcs.student_id=? AND tc.term_id=(SELECT id FROM base_term "
                        + "WHERE deleted=0 AND is_current=1 LIMIT 1) ORDER BY co.course_name,gcs.component_type",
                studentId);
    }

    public Map<String, Object> statistics(Long termId, Long classId, Long courseId) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM grade_record g WHERE g.deleted=0 AND g.status='PUBLISHED' "
                + "AND g.score_mode IN('PERCENTAGE','PERCENT') ");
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
        Map<String, Object> agg = jdbc.queryForMap("SELECT COUNT(*) studentCount,"
                + "COALESCE(AVG(g.total_score),0) avgScore,COALESCE(MAX(g.total_score),0) maxScore,"
                + "COALESCE(MIN(g.total_score),0) minScore,"
                + "COALESCE(SUM(CASE WHEN g.is_pass=1 THEN 1 ELSE 0 END),0) passCount" + where, args.toArray());
        long count = support.asLong(agg.get("studentCount"), 0);
        long pass = support.asLong(agg.get("passCount"), 0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("studentCount", count);
        result.put("avgScore", BigDecimal.valueOf(support.decimal(agg.get("avgScore"), BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP).doubleValue()));
        result.put("maxScore", agg.get("maxScore"));
        result.put("minScore", agg.get("minScore"));
        result.put("passRate", count == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(pass).divide(BigDecimal.valueOf(count), 4, RoundingMode.HALF_UP));
        List<Map<String, Object>> dist = new ArrayList<>();
        int[][] ranges = {{0, 59}, {60, 69}, {70, 79}, {80, 89}, {90, 100}};
        for (int[] r : ranges) {
            List<Object> a = new ArrayList<>(args);
            a.add(r[0]);
            a.add(r[1]);
            Integer n = jdbc.queryForObject("SELECT COUNT(*)" + where + "AND g.total_score BETWEEN ? AND ?",
                    Integer.class, a.toArray());
            Map<String, Object> bucket = new LinkedHashMap<>();
            bucket.put("bucket", r[0] + "-" + r[1]);
            bucket.put("count", n == null ? 0 : n);
            dist.add(bucket);
        }
        result.put("distribution", dist);
        return result;
    }

    public Map<String, Object> gpaDistribution(Long termId) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM grade_record g WHERE g.deleted=0 AND g.status='PUBLISHED' "
                + "AND g.is_effective=1 AND g.score_mode<>'TWO_LEVEL' ");
        if (termId != null) {
            where.append("AND g.term_id=? ");
            args.add(termId);
        }
        where.append("GROUP BY g.student_id");
        List<Map<String, Object>> rows = support.list("SELECT g.student_id studentId,"
                + "SUM(g.grade_point*g.credit)/SUM(g.credit) gpa" + where, args.toArray());
        String[] labels = {"<1.0", "1.0-1.49", "1.5-1.99", "2.0-2.49", "2.5-2.99", "3.0-3.49", ">=3.5"};
        int[] counts = new int[labels.length];
        BigDecimal sum = BigDecimal.ZERO;
        for (Map<String, Object> r : rows) {
            BigDecimal gpa = support.decimal(r.get("gpa"), BigDecimal.ZERO);
            sum = sum.add(gpa);
            double v = gpa.doubleValue();
            if (v < 1.0) counts[0]++;
            else if (v < 1.5) counts[1]++;
            else if (v < 2.0) counts[2]++;
            else if (v < 2.5) counts[3]++;
            else if (v < 3.0) counts[4]++;
            else if (v < 3.5) counts[5]++;
            else counts[6]++;
        }
        List<Map<String, Object>> buckets = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("bucket", labels[i]);
            m.put("count", counts[i]);
            buckets.add(m);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("studentCount", rows.size());
        result.put("avgGpa", rows.isEmpty() ? null
                : sum.divide(BigDecimal.valueOf(rows.size()), 2, RoundingMode.HALF_UP));
        result.put("buckets", buckets);
        return result;
    }

    /** 查询某学生实时 GPA（可指定学期；为空则累计）。 */
    public Map<String, Object> liveGpa(Long studentId, Long termId) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT COALESCE(SUM(g.grade_point*g.credit),0) gp,"
                + "COALESCE(SUM(g.credit),0) credits FROM grade_record g WHERE g.deleted=0 "
                + "AND g.status='PUBLISHED' AND g.is_effective=1 AND g.score_mode<>'TWO_LEVEL' "
                + "AND g.student_id=? ");
        args.add(studentId);
        if (termId != null) {
            sql.append("AND g.term_id=? ");
            args.add(termId);
        }
        Map<String, Object> agg = jdbc.queryForMap(sql.toString(), args.toArray());
        BigDecimal gp = support.decimal(agg.get("gp"), BigDecimal.ZERO);
        BigDecimal credits = support.decimal(agg.get("credits"), BigDecimal.ZERO);
        BigDecimal gpa = credits.compareTo(BigDecimal.ZERO) == 0 ? null
                : gp.divide(credits, 2, RoundingMode.HALF_UP);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("gpa", gpa);
        result.put("credits", credits);
        result.put("gradePoints", gp);
        return result;
    }

    public List<Map<String, Object>> export(Long termId, Long classId, Long courseId) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" FROM grade_record g JOIN base_student s ON s.id=g.student_id "
                + "JOIN base_course co ON co.id=g.course_id LEFT JOIN teach_class tc ON tc.id=g.class_id "
                + "WHERE g.deleted=0 AND g.status='PUBLISHED' ");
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
        return support.list("SELECT s.student_no studentNo,s.student_name studentName,co.course_name courseName,"
                + "tc.class_code classCode,g.total_score totalScore,g.level_result levelResult,"
                + "g.grade_point gradePoint,g.is_pass isPass,g.record_type recordType" + where
                + "ORDER BY s.student_no", args.toArray());
    }
}