package com.fdzcxy.jwc.academic.portal.service;

import com.fdzcxy.jwc.academic.mapper.PortalQueryMapper;
import com.fdzcxy.jwc.academic.portal.support.PortalValueUtils;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.CategoryRequirementVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ElectiveDetailVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.PublicElectiveRuleVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.PublicElectiveVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.RequirementVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 分类学分要求与院选课要求。
 * 院选口径：类别 is_public_elective=1 及其子类别；专业拓展替代院选按
 * plan_credit_substitution.max_credits 封顶，不重复增加总学分。
 */
@Service
@RequiredArgsConstructor
public class RequirementService {

    private final PortalQueryMapper portalQueryMapper;

    public RequirementVO getRequirements(Map<String, Object> program) {
        Long programId = PortalValueUtils.longVal(program, "programId");
        List<Map<String, Object>> requirements = portalQueryMapper.selectRequirements(programId);

        BigDecimal categorySum = BigDecimal.ZERO;
        BigDecimal publicRequired = BigDecimal.ZERO;
        List<CategoryRequirementVO> categories = new ArrayList<>();
        for (Map<String, Object> row : requirements) {
            BigDecimal required = PortalValueUtils.dec(row, "requiredCredits");
            categorySum = categorySum.add(required);
            boolean publicElective = PortalValueUtils.bool(row, "isPublicElective");
            if (publicElective) {
                publicRequired = publicRequired.add(required);
            }

            CategoryRequirementVO category = new CategoryRequirementVO();
            category.setCategoryId(PortalValueUtils.longVal(row, "categoryId"));
            category.setParentId(PortalValueUtils.longVal(row, "parentId"));
            category.setCategoryCode(PortalValueUtils.str(row, "categoryCode"));
            category.setCategoryName(PortalValueUtils.str(row, "categoryName"));
            category.setCategoryType(PortalValueUtils.str(row, "categoryType"));
            category.setLevel(PortalValueUtils.intVal(row, "level"));
            category.setRequiredCredits(PortalValueUtils.scale(required, 2));
            category.setElectiveCredits(PortalValueUtils.scale(
                    PortalValueUtils.dec(row, "electiveCredits"), 2));
            category.setIsPublicElective(publicElective);
            categories.add(category);
        }

        BigDecimal programTotal = PortalValueUtils.dec(program, "totalCredits");
        RequirementVO vo = new RequirementVO();
        vo.setProgramId(programId);
        vo.setProgramName(PortalValueUtils.str(program, "programName"));
        vo.setTotalRequiredCredits(PortalValueUtils.scale(programTotal, 2));
        vo.setCategorySumCredits(PortalValueUtils.scale(categorySum, 2));
        vo.setConsistent(programTotal.compareTo(categorySum) == 0);
        vo.setCategories(categories);

        PublicElectiveRuleVO rule = new PublicElectiveRuleVO();
        rule.setConfigured(publicRequired.compareTo(BigDecimal.ZERO) > 0);
        rule.setRequiredCredits(PortalValueUtils.scale(publicRequired, 2));
        vo.setPublicElective(rule);
        return vo;
    }

    public PublicElectiveVO getPublicElective(Map<String, Object> student, Map<String, Object> program) {
        Long studentId = PortalValueUtils.longVal(student, "studentId");
        Long programId = PortalValueUtils.longVal(program, "programId");
        List<Map<String, Object>> requirements = portalQueryMapper.selectRequirements(programId);

        Set<Long> publicCategories = new HashSet<>();
        Map<Long, Long> parentById = new HashMap<>();
        BigDecimal required = BigDecimal.ZERO;
        for (Map<String, Object> row : requirements) {
            Long categoryId = PortalValueUtils.longVal(row, "categoryId");
            parentById.put(categoryId, PortalValueUtils.longVal(row, "parentId"));
            if (PortalValueUtils.bool(row, "isPublicElective")) {
                publicCategories.add(categoryId);
                required = required.add(PortalValueUtils.dec(row, "requiredCredits"));
            }
        }
        boolean configured = !publicCategories.isEmpty();

        Map<String, Object> currentTerm = portalQueryMapper.selectCurrentTerm();
        Long currentTermId = currentTerm == null ? null : PortalValueUtils.longVal(currentTerm, "termId");
        List<Map<String, Object>> grades = portalQueryMapper.selectEffectiveGrades(studentId);
        List<Map<String, Object>> selections = currentTermId == null
                ? List.of()
                : portalQueryMapper.selectCurrentSelections(studentId, programId, currentTermId);
        List<Map<String, Object>> recognitions = portalQueryMapper.selectRecognitions(studentId);
        Map<String, Object> capRow = portalQueryMapper.selectSubstitutionCap(programId);
        BigDecimal cap = capRow == null ? BigDecimal.ZERO : PortalValueUtils.dec(capRow, "substitutionCap");

        BigDecimal earned = BigDecimal.ZERO;
        BigDecimal studying = BigDecimal.ZERO;
        BigDecimal recognized = BigDecimal.ZERO;
        BigDecimal substitution = BigDecimal.ZERO;
        List<ElectiveDetailVO> details = new ArrayList<>();

        for (Map<String, Object> grade : grades) {
            Long categoryId = PortalValueUtils.longVal(grade, "categoryId");
            if (!PortalValueUtils.bool(grade, "isPass")
                    || !isPublic(categoryId, publicCategories, parentById)) {
                continue;
            }
            BigDecimal credit = PortalValueUtils.dec(grade, "credit");
            earned = earned.add(credit);
            details.add(detailFromGrade(grade, credit, "GRADE"));
        }

        for (Map<String, Object> selection : selections) {
            Long categoryId = PortalValueUtils.longVal(selection, "categoryId");
            if (!isPublic(categoryId, publicCategories, parentById)) {
                continue;
            }
            BigDecimal credit = PortalValueUtils.dec(selection, "credit");
            studying = studying.add(credit);
            ElectiveDetailVO detail = new ElectiveDetailVO();
            detail.setCourseId(PortalValueUtils.longVal(selection, "courseId"));
            detail.setCourseCode(PortalValueUtils.str(selection, "courseCode"));
            detail.setCourseName(PortalValueUtils.str(selection, "courseName"));
            detail.setCategoryName(PortalValueUtils.str(selection, "categoryName"));
            detail.setCredit(PortalValueUtils.scale(credit, 2));
            detail.setTermId(PortalValueUtils.longVal(selection, "termId"));
            detail.setSourceType("STUDYING");
            details.add(detail);
        }

        for (Map<String, Object> recognition : recognitions) {
            Long categoryId = PortalValueUtils.longVal(recognition, "categoryId");
            if (!isPublic(categoryId, publicCategories, parentById)) {
                continue;
            }
            BigDecimal credit = PortalValueUtils.dec(recognition, "credits");
            if ("SUBSTITUTION".equals(PortalValueUtils.str(recognition, "sourceType"))) {
                substitution = substitution.add(credit);
            } else {
                recognized = recognized.add(credit);
            }
            ElectiveDetailVO detail = new ElectiveDetailVO();
            detail.setCourseId(PortalValueUtils.longVal(recognition, "courseId"));
            detail.setCourseCode(PortalValueUtils.str(recognition, "courseCode"));
            detail.setCourseName(PortalValueUtils.str(recognition, "courseName"));
            detail.setCategoryName(PortalValueUtils.str(recognition, "categoryName"));
            detail.setCredit(PortalValueUtils.scale(credit, 2));
            detail.setSourceType("SUBSTITUTION".equals(PortalValueUtils.str(recognition, "sourceType"))
                    ? "SUBSTITUTION" : "RECOGNITION");
            details.add(detail);
        }

        substitution = substitution.min(cap.max(BigDecimal.ZERO));
        BigDecimal gap = required.subtract(earned).subtract(recognized).subtract(substitution);
        if (gap.compareTo(BigDecimal.ZERO) < 0) {
            gap = BigDecimal.ZERO;
        }

        PublicElectiveVO vo = new PublicElectiveVO();
        vo.setProgramId(programId);
        vo.setConfigured(configured);
        vo.setRequiredCredits(PortalValueUtils.scale(required, 2));
        vo.setEarnedCredits(PortalValueUtils.scale(earned, 2));
        vo.setStudyingCredits(PortalValueUtils.scale(studying, 2));
        vo.setRecognizedCredits(PortalValueUtils.scale(recognized, 2));
        vo.setSubstitutionCredits(PortalValueUtils.scale(substitution, 2));
        vo.setSubstitutionCap(PortalValueUtils.scale(cap, 2));
        vo.setGapCredits(PortalValueUtils.scale(gap, 2));
        vo.setDetails(details);
        return vo;
    }

    private ElectiveDetailVO detailFromGrade(Map<String, Object> grade, BigDecimal credit, String sourceType) {
        ElectiveDetailVO detail = new ElectiveDetailVO();
        detail.setCourseId(PortalValueUtils.longVal(grade, "courseId"));
        detail.setCourseCode(PortalValueUtils.str(grade, "courseCode"));
        detail.setCourseName(PortalValueUtils.str(grade, "courseName"));
        detail.setCategoryName(PortalValueUtils.str(grade, "categoryName"));
        detail.setCredit(PortalValueUtils.scale(credit, 2));
        detail.setScoreMode(PortalValueUtils.str(grade, "scoreMode"));
        detail.setTotalScore(PortalValueUtils.scale(PortalValueUtils.dec(grade, "totalScore"), 2));
        detail.setLevelResult(PortalValueUtils.str(grade, "levelResult"));
        detail.setIsPass(PortalValueUtils.bool(grade, "isPass"));
        detail.setTermId(PortalValueUtils.longVal(grade, "termId"));
        detail.setTermName(PortalValueUtils.str(grade, "termName"));
        detail.setSourceType(sourceType);
        return detail;
    }

    private boolean isPublic(Long categoryId, Set<Long> publicCategories, Map<Long, Long> parentById) {
        Long cursor = categoryId;
        for (int depth = 0; cursor != null && depth < 20; depth++) {
            if (publicCategories.contains(cursor)) {
                return true;
            }
            cursor = parentById.get(cursor);
        }
        return false;
    }
}