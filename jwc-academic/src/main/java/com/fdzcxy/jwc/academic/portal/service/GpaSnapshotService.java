package com.fdzcxy.jwc.academic.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.entity.StuGpaSnapshot;
import com.fdzcxy.jwc.academic.mapper.PortalQueryMapper;
import com.fdzcxy.jwc.academic.mapper.StuGpaSnapshotMapper;
import com.fdzcxy.jwc.academic.portal.support.PortalValueUtils;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.StudyProgressVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.TermGpaVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.WarningVO;
import lombok.RequiredArgsConstructor;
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
 * 学业进度。GPA 口径（P0-02 默认）：
 * - 仅统计 status=PUBLISHED、is_effective=1 且 score_mode != 'TWO_LEVEL' 的成绩；
 * - 课程学分绩点 = grade_point × credit；
 * - GPA = Σ课程学分绩点 / Σ学分，保留 2 位；
 * - 学期、累计各算一份快照，查询时惰性重算。
 */
@Service
@RequiredArgsConstructor
public class GpaSnapshotService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final PortalQueryMapper portalQueryMapper;
    private final StuGpaSnapshotMapper gpaSnapshotMapper;

    @Transactional(rollbackFor = Exception.class)
    public StudyProgressVO getOrRebuild(Map<String, Object> student, Map<String, Object> currentTerm) {
        Long studentId = PortalValueUtils.longVal(student, "studentId");
        Long currentTermId = currentTerm == null ? null : PortalValueUtils.longVal(currentTerm, "termId");
        Integer currentTermNo = currentTerm == null ? null : PortalValueUtils.intVal(currentTerm, "termNo");
        String currentTermName = currentTerm == null ? null : PortalValueUtils.str(currentTerm, "termName");

        List<Map<String, Object>> grades = portalQueryMapper.selectGpaGrades(studentId);
        Accumulator total = new Accumulator();
        Accumulator term = new Accumulator();
        Map<Long, Accumulator> termAcc = new LinkedHashMap<>();
        Map<Long, String> termNameMap = new LinkedHashMap<>();
        Map<Long, String> academicYearMap = new LinkedHashMap<>();
        for (Map<String, Object> grade : grades) {
            if ("TWO_LEVEL".equals(PortalValueUtils.str(grade, "scoreMode"))) {
                continue;
            }
            BigDecimal credit = PortalValueUtils.dec(grade, "credit");
            BigDecimal point = PortalValueUtils.dec(grade, "gradePoint");
            total.add(credit, point);
            Long gradeTermId = PortalValueUtils.longVal(grade, "termId");
            if (gradeTermId != null && gradeTermId > 0) {
                termAcc.computeIfAbsent(gradeTermId, key -> new Accumulator()).add(credit, point);
                termNameMap.putIfAbsent(gradeTermId, PortalValueUtils.str(grade, "termName"));
                academicYearMap.putIfAbsent(gradeTermId, PortalValueUtils.str(grade, "academicYear"));
            }
            if (currentTermId != null && currentTermId.equals(gradeTermId)) {
                term.add(credit, point);
            }
        }

        BigDecimal termGpa = term.gpa();
        BigDecimal cumulativeGpa = total.gpa();
        LocalDateTime now = LocalDateTime.now();

        // 历史学期也幂等落快照：首次访问时一次性补齐，后续只更新变化学期。
        for (Map.Entry<Long, Accumulator> entry : termAcc.entrySet()) {
            Accumulator value = entry.getValue();
            if (value.credits.compareTo(BigDecimal.ZERO) > 0) {
                upsert(studentId, "TERM", entry.getKey(), academicYearMap.get(entry.getKey()),
                        value.gpa(), value.credits, value.gradePoints, now);
            }
        }
        if (total.credits.compareTo(BigDecimal.ZERO) > 0) {
            upsert(studentId, "CUMULATIVE", null, "ALL",
                    cumulativeGpa, total.credits, total.gradePoints, now);
        }

        StudyProgressVO vo = new StudyProgressVO();
        vo.setStudentId(studentId);
        vo.setStudyStatus(PortalValueUtils.str(student, "studyStatus"));
        vo.setCurrentTermId(currentTermId);
        vo.setCurrentTermName(currentTermName == null && currentTermNo != null
                ? "第" + currentTermNo + "学期" : currentTermName);
        vo.setTermGpa(termGpa);
        vo.setTermCredits(scale2(term.credits));
        vo.setTermGradePoints(scale2(term.gradePoints));
        vo.setCumulativeGpa(cumulativeGpa);
        vo.setCumulativeCredits(scale2(total.credits));
        vo.setCumulativeGradePoints(scale2(total.gradePoints));

        Map<String, Object> warningRow = portalQueryMapper.selectWarning(studentId);
        WarningVO warning = new WarningVO();
        warning.setHasWarning(warningRow != null);
        if (warningRow != null) {
            warning.setWarnType(PortalValueUtils.str(warningRow, "warnType"));
            warning.setLevel(PortalValueUtils.str(warningRow, "level"));
            warning.setTermId(PortalValueUtils.longVal(warningRow, "termId"));
            warning.setAcademicYear(PortalValueUtils.str(warningRow, "academicYear"));
            warning.setGpa(PortalValueUtils.scale(PortalValueUtils.dec(warningRow, "gpa"), 2));
            warning.setFailedCredits(PortalValueUtils.scale(
                    PortalValueUtils.dec(warningRow, "failedCredits"), 2));
            warning.setTotalCredits(PortalValueUtils.scale(
                    PortalValueUtils.dec(warningRow, "totalCredits"), 2));
            warning.setRatio(PortalValueUtils.scale(PortalValueUtils.dec(warningRow, "ratio"), 4));
            warning.setStatus(PortalValueUtils.str(warningRow, "status"));
            warning.setThresholdSnapshot(PortalValueUtils.str(warningRow, "thresholdSnapshot"));
        }
        vo.setWarning(warning);

        List<Long> orderedTermIds = new ArrayList<>(termAcc.keySet());
        orderedTermIds.sort((left, right) -> Long.compare(right, left));

        List<TermGpaVO> history = new ArrayList<>();
        for (Long historyTermId : orderedTermIds) {
            Accumulator value = termAcc.get(historyTermId);
            if (value.credits.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (history.size() >= 8) {
                break;
            }
            TermGpaVO termVo = new TermGpaVO();
            termVo.setTermId(historyTermId);
            termVo.setTermName(termNameMap.get(historyTermId));
            termVo.setAcademicYear(academicYearMap.get(historyTermId));
            termVo.setGpa(value.gpa());
            termVo.setTotalCredits(scale2(value.credits));
            termVo.setCalcTime(now.format(DATE_TIME));
            history.add(termVo);
        }
        vo.setTermHistory(history);
        return vo;
    }

    private void upsert(Long studentId, String statType, Long termId, String academicYear,
                        BigDecimal gpa, BigDecimal credits, BigDecimal gradePoints, LocalDateTime now) {
        // 表结构约定 term_id 非空，累计快照用 0 表示“非学期”；不能传 null，
        // 否则 INSERT 会落到默认值 0，而 SELECT 用 IS NULL 查不到，重复插入触发唯一键冲突。
        Long normalizedTermId = termId == null ? 0L : termId;
        LambdaQueryWrapper<StuGpaSnapshot> wrapper = new LambdaQueryWrapper<StuGpaSnapshot>()
                .eq(StuGpaSnapshot::getStudentId, studentId)
                .eq(StuGpaSnapshot::getStatType, statType)
                .eq(StuGpaSnapshot::getTermId, normalizedTermId);
        wrapper.last("LIMIT 1");
        StuGpaSnapshot entity = gpaSnapshotMapper.selectOne(wrapper);
        if (entity == null) {
            entity = new StuGpaSnapshot();
            entity.setStudentId(studentId);
            entity.setStatType(statType);
            entity.setTermId(normalizedTermId);
            entity.setAcademicYear(academicYear);
            entity.setVersion(1);
            fill(entity, gpa, credits, gradePoints, now);
            gpaSnapshotMapper.insert(entity);
        } else {
            entity.setAcademicYear(academicYear);
            entity.setVersion(entity.getVersion() == null ? 1 : entity.getVersion() + 1);
            fill(entity, gpa, credits, gradePoints, now);
            gpaSnapshotMapper.updateById(entity);
        }
    }

    private void fill(StuGpaSnapshot entity, BigDecimal gpa, BigDecimal credits,
                      BigDecimal gradePoints, LocalDateTime now) {
        entity.setGpa(gpa);
        entity.setTotalCredits(scale2(credits));
        entity.setTotalGradePoints(scale2(gradePoints));
        entity.setCalcTime(now);
    }

    private static BigDecimal scale2(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static final class Accumulator {
        private BigDecimal credits = BigDecimal.ZERO;
        private BigDecimal gradePoints = BigDecimal.ZERO;

        private void add(BigDecimal credit, BigDecimal point) {
            if (credit == null || credit.compareTo(BigDecimal.ZERO) <= 0) {
                return;
            }
            credits = credits.add(credit);
            gradePoints = gradePoints.add(credit.multiply(point == null ? BigDecimal.ZERO : point));
        }

        private BigDecimal gpa() {
            if (credits.compareTo(BigDecimal.ZERO) == 0) {
                return null;
            }
            return gradePoints.divide(credits, 2, RoundingMode.HALF_UP);
        }
    }
}