package com.fdzcxy.jwc.academic.portal.service;

import com.fdzcxy.jwc.academic.mapper.PortalQueryMapper;
import com.fdzcxy.jwc.academic.portal.support.PortalValueUtils;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ProgramCourseVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ProgramSummaryVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ProgramTermVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ProgramVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 我的培养计划查询。按学期分组返回课程，并给出每门课的学习状态。
 */
@Service
@RequiredArgsConstructor
public class ProgramQueryService {

    private final PortalQueryMapper portalQueryMapper;

    public ProgramVO getMyProgram(Map<String, Object> student, Map<String, Object> program,
                                  Map<String, Object> currentTerm, Integer termNo) {
        Long studentId = PortalValueUtils.longVal(student, "studentId");
        Long programId = PortalValueUtils.longVal(program, "programId");
        Long currentTermId = currentTerm == null ? null : PortalValueUtils.longVal(currentTerm, "termId");
        Integer currentTermNo = currentTerm == null ? null : PortalValueUtils.intVal(currentTerm, "termNo");

        List<Map<String, Object>> courses = portalQueryMapper.selectProgramCourses(programId);
        List<Map<String, Object>> grades = portalQueryMapper.selectEffectiveGrades(studentId);
        List<Map<String, Object>> selections = currentTermId == null
                ? List.of()
                : portalQueryMapper.selectCurrentSelections(studentId, programId, currentTermId);

        Set<Long> passedCourses = new HashSet<>();
        Set<Long> failedCourses = new HashSet<>();
        for (Map<String, Object> grade : grades) {
            Long courseId = PortalValueUtils.longVal(grade, "courseId");
            if (courseId == null) {
                continue;
            }
            if (PortalValueUtils.bool(grade, "isPass")) {
                passedCourses.add(courseId);
            } else {
                failedCourses.add(courseId);
            }
        }
        Set<Long> studyingCourses = new HashSet<>();
        for (Map<String, Object> selection : selections) {
            studyingCourses.add(PortalValueUtils.longVal(selection, "courseId"));
        }

        Map<Integer, List<ProgramCourseVO>> byTerm = new LinkedHashMap<>();
        int courseCount = 0;
        int passedCourseCount = 0;
        BigDecimal totalCredits = BigDecimal.ZERO;
        BigDecimal passedCredits = BigDecimal.ZERO;

        for (Map<String, Object> course : courses) {
            Integer courseTermNo = PortalValueUtils.intVal(course, "termNo");
            BigDecimal credit = PortalValueUtils.dec(course, "credit");
            Long courseId = PortalValueUtils.longVal(course, "courseId");

            ProgramCourseVO vo = new ProgramCourseVO();
            vo.setProgramCourseId(PortalValueUtils.longVal(course, "programCourseId"));
            vo.setCourseId(courseId);
            vo.setCourseCode(PortalValueUtils.str(course, "courseCode"));
            vo.setCourseName(PortalValueUtils.str(course, "courseName"));
            vo.setCategoryId(PortalValueUtils.longVal(course, "categoryId"));
            vo.setCategoryName(PortalValueUtils.str(course, "categoryName"));
            vo.setCredit(PortalValueUtils.scale(credit, 2));
            vo.setTotalHours(PortalValueUtils.intVal(course, "totalHours"));
            vo.setAssessType(PortalValueUtils.str(course, "assessType"));
            vo.setCourseAttr(PortalValueUtils.str(course, "courseAttr"));
            vo.setSortNo(PortalValueUtils.intVal(course, "sortNo"));

            if (courseId != null && passedCourses.contains(courseId)) {
                vo.setStudyStatus("PASSED");
                passedCourseCount++;
                passedCredits = passedCredits.add(credit);
            } else if (courseId != null && failedCourses.contains(courseId)) {
                vo.setStudyStatus("FAILED");
            } else if (courseId != null && studyingCourses.contains(courseId)) {
                vo.setStudyStatus("STUDYING");
            } else {
                vo.setStudyStatus("NOT_STARTED");
            }

            byTerm.computeIfAbsent(courseTermNo == null ? 0 : courseTermNo, key -> new ArrayList<>())
                    .add(vo);
            courseCount++;
            totalCredits = totalCredits.add(credit);
        }

        List<ProgramTermVO> terms = new ArrayList<>();
        for (Map.Entry<Integer, List<ProgramCourseVO>> entry : byTerm.entrySet()) {
            if (termNo != null && !termNo.equals(entry.getKey())) {
                continue;
            }
            ProgramTermVO term = new ProgramTermVO();
            term.setTermNo(entry.getKey());
            term.setTermName("第" + entry.getKey() + "学期");
            BigDecimal termCredits = entry.getValue().stream()
                    .map(ProgramCourseVO::getCredit)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            term.setRequiredCredits(PortalValueUtils.scale(termCredits, 2));
            term.setCourses(entry.getValue());
            terms.add(term);
        }
        terms.sort(Comparator.comparing(ProgramTermVO::getTermNo));

        ProgramSummaryVO summary = new ProgramSummaryVO();
        summary.setCourseCount(courseCount);
        summary.setTotalCredits(PortalValueUtils.scale(totalCredits, 2));
        summary.setPassedCourseCount(passedCourseCount);
        summary.setPassedCredits(PortalValueUtils.scale(passedCredits, 2));

        ProgramVO vo = new ProgramVO();
        vo.setProgramId(programId);
        vo.setProgramCode(PortalValueUtils.str(program, "programCode"));
        vo.setProgramName(PortalValueUtils.str(program, "programName"));
        vo.setVersionNo(PortalValueUtils.intVal(program, "versionNo"));
        vo.setMajorName(PortalValueUtils.str(program, "majorName"));
        vo.setDirectionName(PortalValueUtils.str(program, "directionName"));
        vo.setGradeYear(PortalValueUtils.intVal(program, "gradeYear"));
        vo.setDurationYears(PortalValueUtils.scale(PortalValueUtils.dec(program, "durationYears"), 1));
        vo.setTotalCredits(PortalValueUtils.scale(PortalValueUtils.dec(program, "totalCredits"), 2));
        vo.setCurrentTermId(currentTermId);
        vo.setCurrentTermNo(currentTermNo);
        vo.setTerms(terms);
        vo.setSummary(summary);
        return vo;
    }

    /**
     * 仅返回课程状态索引，供其他服务复用，避免重复查询。
     */
    public Map<Long, String> buildStatusIndex(Map<String, Object> student, Map<String, Object> program) {
        Long studentId = PortalValueUtils.longVal(student, "studentId");
        Long programId = PortalValueUtils.longVal(program, "programId");
        Map<String, Object> currentTerm = portalQueryMapper.selectCurrentTerm();
        Long currentTermId = currentTerm == null ? null : PortalValueUtils.longVal(currentTerm, "termId");

        Map<Long, String> result = new HashMap<>();
        portalQueryMapper.selectEffectiveGrades(studentId).forEach(grade -> {
            Long courseId = PortalValueUtils.longVal(grade, "courseId");
            if (courseId != null && PortalValueUtils.bool(grade, "isPass")) {
                result.put(courseId, "PASSED");
            }
        });
        if (currentTermId != null) {
            portalQueryMapper.selectCurrentSelections(studentId, programId, currentTermId).forEach(selection -> {
                Long courseId = PortalValueUtils.longVal(selection, "courseId");
                if (courseId != null) {
                    result.putIfAbsent(courseId, "STUDYING");
                }
            });
        }
        return result;
    }
}