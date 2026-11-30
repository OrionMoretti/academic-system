package com.fdzcxy.jwc.academic.grade.service;

import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 有效成绩与 GPA 结算。
 * 有效成绩口径：补考记录优先（含不及格）；重修/刷分取最高档案成绩；否则取最近一次。
 */
@Service
@RequiredArgsConstructor
public class GradeSettlementService {

    private final JdbcTemplate jdbc;
    private final GradeSupport support;
    private final GradeCalculator calculator;

    @Transactional
    public void settleClass(Long classId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT DISTINCT student_id,course_id FROM grade_record WHERE deleted=0 AND class_id=?", classId);
        for (Map<String, Object> r : rows) {
            recalculate(support.asLong(r.get("student_id"), 0), support.asLong(r.get("course_id"), 0));
        }
        rebuildGpaForClass(classId);
    }

    /** 重算同一学生同一课程的有效记录。 */
    @Transactional
    public void recalculate(Long studentId, Long courseId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT * FROM grade_record WHERE deleted=0 AND status='PUBLISHED' "
                        + "AND student_id=? AND course_id=? ORDER BY attempt_no,id", studentId, courseId);
        if (rows.isEmpty()) {
            return;
        }
        for (Map<String, Object> r : rows) {
            BigDecimal raw = support.decimal(r.get("total_score"));
            boolean pass = support.asInt(r.get("is_pass"), 0) == 1;
            BigDecimal archive = calculator.archive(support.str(r.get("record_type")), raw, pass);
            jdbc.update("UPDATE grade_record SET archive_score=? WHERE id=?", archive, r.get("id"));
            r.put("archive_score", archive);
        }
        Map<String, Object> chosen = choose(rows);
        for (Map<String, Object> r : rows) {
            int effective = chosen != null
                    && support.asLong(r.get("id"), 0) == support.asLong(chosen.get("id"), 0) ? 1 : 0;
            jdbc.update("UPDATE grade_record SET is_effective=? WHERE id=?", effective, r.get("id"));
        }
    }

    private Map<String, Object> choose(List<Map<String, Object>> rows) {
        List<Map<String, Object>> makeups = rows.stream()
                .filter(r -> "MAKEUP".equals(support.str(r.get("record_type")))).toList();
        if (!makeups.isEmpty()) {
            return makeups.get(makeups.size() - 1);
        }
        List<Map<String, Object>> passed = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            if (support.asInt(r.get("is_pass"), 0) == 1) {
                passed.add(r);
            }
        }
        List<Map<String, Object>> candidates = passed.isEmpty() ? rows : passed;
        Map<String, Object> best = null;
        for (Map<String, Object> r : candidates) {
            if (best == null) {
                best = r;
                continue;
            }
            BigDecimal a = support.decimal(r.get("archive_score"), BigDecimal.ZERO);
            BigDecimal b = support.decimal(best.get("archive_score"), BigDecimal.ZERO);
            int cmp = a.compareTo(b);
            if (cmp > 0 || (cmp == 0 && support.asInt(r.get("attempt_no"), 0)
                    > support.asInt(best.get("attempt_no"), 0))) {
                best = r;
            }
        }
        return best;
    }

    /** 发布后重建该教学班学生 GPA。 */
    public void rebuildGpaForClass(Long classId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT DISTINCT student_id FROM grade_record WHERE deleted=0 AND class_id=?", classId);
        for (Map<String, Object> r : rows) {
            rebuildGpa(support.asLong(r.get("student_id"), 0));
        }
    }

    /** 重建学生 TERM/YEAR/CUMULATIVE 快照。 */
    @Transactional
    public void rebuildGpa(Long studentId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT g.term_id,g.grade_point,g.credit,t.academic_year,t.term_code "
                        + "FROM grade_record g JOIN base_term t ON t.id=g.term_id "
                        + "WHERE g.deleted=0 AND g.status='PUBLISHED' AND g.is_effective=1 "
                        + "AND g.score_mode<>'TWO_LEVEL' AND g.student_id=?", studentId);
        Map<Long, BigDecimal[]> termMap = new LinkedHashMap<>();
        Map<Long, String> termYearMap = new LinkedHashMap<>();
        Map<String, BigDecimal[]> yearMap = new LinkedHashMap<>();
        BigDecimal[] all = new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
        for (Map<String, Object> r : rows) {
            Long termId = support.asLong(r.get("term_id"), 0);
            String year = support.str(r.get("academic_year"));
            BigDecimal point = support.decimal(r.get("grade_point"), BigDecimal.ZERO);
            BigDecimal credit = support.decimal(r.get("credit"), BigDecimal.ZERO);
            BigDecimal gp = point.multiply(credit);
            termMap.computeIfAbsent(termId, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            termMap.get(termId)[0] = termMap.get(termId)[0].add(gp);
            termMap.get(termId)[1] = termMap.get(termId)[1].add(credit);
            if (!year.isBlank()) {
                termYearMap.put(termId, year);
            }
            if (!year.isBlank()) {
                yearMap.computeIfAbsent(year, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                yearMap.get(year)[0] = yearMap.get(year)[0].add(gp);
                yearMap.get(year)[1] = yearMap.get(year)[1].add(credit);
            }
            all[0] = all[0].add(gp);
            all[1] = all[1].add(credit);
        }
        for (Map.Entry<Long, BigDecimal[]> e : termMap.entrySet()) {
            upsert(studentId, "TERM", e.getKey(), termYearMap.getOrDefault(e.getKey(), "UNKNOWN"), e.getValue());
        }
        for (Map.Entry<String, BigDecimal[]> e : yearMap.entrySet()) {
            upsert(studentId, "YEAR", 0L, e.getKey(), e.getValue());
        }
        upsert(studentId, "CUMULATIVE", 0L, "ALL", all);
    }

    private void upsert(Long studentId, String type, Long termId, String year, BigDecimal[] gpCredit) {
        BigDecimal gpa = gpCredit[1].compareTo(BigDecimal.ZERO) == 0 ? null
                : gpCredit[0].divide(gpCredit[1], 2, RoundingMode.HALF_UP);
        jdbc.update("INSERT INTO stu_gpa_snapshot(student_id,stat_type,term_id,academic_year,gpa,"
                        + "total_credits,total_grade_points,calc_time,version,create_by,update_by) "
                        + "VALUES(?,?,?,?,?,?,?,NOW(),0,?,?) "
                        + "ON DUPLICATE KEY UPDATE gpa=VALUES(gpa),total_credits=VALUES(total_credits),"
                        + "total_grade_points=VALUES(total_grade_points),calc_time=NOW(),"
                        + "version=version+1,update_by=VALUES(update_by)",
                studentId, type, termId == null ? 0L : termId, year, gpa,
                gpCredit[1], gpCredit[0], support.userId(), support.userId());
    }

    public Map<String, Object> myGpa(Long studentId) {
        rebuildGpa(studentId);
        List<Map<String, Object>> rows = support.list(
                "SELECT stat_type statType,term_id termId,academic_year academicYear,gpa,total_credits credits,"
                        + "total_grade_points gradePoints,calc_time calcTime "
                        + "FROM stu_gpa_snapshot WHERE deleted=0 AND student_id=? ORDER BY stat_type,term_id",
                studentId);
        Map<String, Object> result = new LinkedHashMap<>();
        BigDecimal termGpa = null;
        BigDecimal yearGpa = null;
        BigDecimal cumulativeGpa = null;
        for (Map<String, Object> r : rows) {
            String type = support.str(r.get("statType"));
            if ("TERM".equals(type)) {
                termGpa = support.decimal(r.get("gpa"));
            } else if ("YEAR".equals(type)) {
                yearGpa = support.decimal(r.get("gpa"));
            } else if ("CUMULATIVE".equals(type)) {
                cumulativeGpa = support.decimal(r.get("gpa"));
            }
        }
        result.put("termGpa", termGpa);
        result.put("yearGpa", yearGpa);
        result.put("cumulativeGpa", cumulativeGpa);
        result.put("details", rows);
        return result;
    }
}