package com.fdzcxy.jwc.academic.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.academic.entity.StuCreditLedger;
import com.fdzcxy.jwc.academic.mapper.PortalQueryMapper;
import com.fdzcxy.jwc.academic.mapper.StuCreditLedgerMapper;
import com.fdzcxy.jwc.academic.portal.support.PortalValueUtils;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.CreditLedgerVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.CreditSummaryVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.LedgerCategoryVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.LedgerSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 学分账本重算服务。算法见 docs/07 §4.3：
 * 1) 按方案要求行建立类别树；
 * 2) 收集已修（GRADE）、在修（STUDYING）、认定（RECOGNITION）三类贡献；
 * 3) 同一课程只计一次，认定学分不重复加总；
 * 4) 每个类别聚合“自身+所有后代类别”的贡献；
 * 5) 账本行 upsert，总学分按课程去重。
 */
@Service
@RequiredArgsConstructor
public class CreditLedgerService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final PortalQueryMapper portalQueryMapper;
    private final StuCreditLedgerMapper ledgerMapper;

    /**
     * 重算并返回账本。
     *
     * @param student 学生行（base_student 联表结果）
     * @param program 培养方案行
     */
    @Transactional(rollbackFor = Exception.class)
    public LedgerResult rebuild(Map<String, Object> student, Map<String, Object> program) {
        Long studentId = PortalValueUtils.longVal(student, "studentId");
        Long programId = PortalValueUtils.longVal(program, "programId");
        String programName = PortalValueUtils.str(program, "programName");

        List<Map<String, Object>> requirements = portalQueryMapper.selectRequirements(programId);
        List<Map<String, Object>> grades = portalQueryMapper.selectEffectiveGrades(studentId);
        Map<String, Object> currentTerm = portalQueryMapper.selectCurrentTerm();
        Long currentTermId = currentTerm == null ? null : PortalValueUtils.longVal(currentTerm, "termId");
        List<Map<String, Object>> selections = currentTermId == null
                ? List.of()
                : portalQueryMapper.selectCurrentSelections(studentId, programId, currentTermId);
        List<Map<String, Object>> recognitions = portalQueryMapper.selectRecognitions(studentId);

        // 1. 替代认定：只改课程归属类别，不新增学分
        Map<Long, Long> substitutionCategory = new HashMap<>();
        for (Map<String, Object> recognition : recognitions) {
            if ("SUBSTITUTION".equals(PortalValueUtils.str(recognition, "sourceType"))) {
                Long courseId = PortalValueUtils.longVal(recognition, "courseId");
                Long categoryId = PortalValueUtils.longVal(recognition, "categoryId");
                if (courseId != null && categoryId != null) {
                    substitutionCategory.put(courseId, categoryId);
                }
            }
        }

        // 2. 已修贡献：同一课程只保留一条
        Map<Long, Contribution> gradeContributions = new LinkedHashMap<>();
        Set<Long> passedCourseIds = new HashSet<>();
        for (Map<String, Object> grade : grades) {
            Long courseId = PortalValueUtils.longVal(grade, "courseId");
            if (courseId == null) {
                continue;
            }
            if (PortalValueUtils.bool(grade, "isPass")) {
                passedCourseIds.add(courseId);
            }
            if (!PortalValueUtils.bool(grade, "isPass")) {
                continue;
            }
            Long categoryId = substitutionCategory.getOrDefault(
                    courseId, PortalValueUtils.longVal(grade, "categoryId"));
            BigDecimal credit = PortalValueUtils.dec(grade, "credit");
            gradeContributions.putIfAbsent(courseId,
                    new Contribution(courseId, categoryId, credit, Source.GRADE));
        }

        // 3. 在修贡献：排除已有及格成绩的课程
        Map<Long, Contribution> studyingContributions = new LinkedHashMap<>();
        for (Map<String, Object> selection : selections) {
            Long courseId = PortalValueUtils.longVal(selection, "courseId");
            if (courseId == null || passedCourseIds.contains(courseId)) {
                continue;
            }
            studyingContributions.putIfAbsent(courseId, new Contribution(
                    courseId,
                    PortalValueUtils.longVal(selection, "categoryId"),
                    PortalValueUtils.dec(selection, "credit"),
                    Source.STUDYING));
        }

        // 4. 认定贡献：SUBSTITUTION 不计学分；已修/在修课程不重复计
        Map<String, Contribution> recognitionContributions = new LinkedHashMap<>();
        for (Map<String, Object> recognition : recognitions) {
            String sourceType = PortalValueUtils.str(recognition, "sourceType");
            if ("SUBSTITUTION".equals(sourceType)) {
                continue;
            }
            Long courseId = PortalValueUtils.longVal(recognition, "courseId");
            if (courseId != null && (passedCourseIds.contains(courseId)
                    || studyingContributions.containsKey(courseId))) {
                continue;
            }
            Long recognitionId = PortalValueUtils.longVal(recognition, "recognitionId");
            String key = "R" + (recognitionId == null ? recognition.hashCode() : recognitionId);
            recognitionContributions.putIfAbsent(key, new Contribution(
                    courseId,
                    PortalValueUtils.longVal(recognition, "categoryId"),
                    PortalValueUtils.dec(recognition, "credits"),
                    Source.RECOGNITION));
        }

        // 5. 类别树：parentId 来自 base_course_category
        Map<Long, Map<String, Object>> requirementByCategory = new LinkedHashMap<>();
        Map<Long, Long> parentById = new HashMap<>();
        for (Map<String, Object> requirement : requirements) {
            Long categoryId = PortalValueUtils.longVal(requirement, "categoryId");
            if (categoryId != null) {
                requirementByCategory.putIfAbsent(categoryId, requirement);
                parentById.put(categoryId, PortalValueUtils.longVal(requirement, "parentId"));
            }
        }

        BigDecimal totalRequired = BigDecimal.ZERO;
        BigDecimal totalEarned = BigDecimal.ZERO;
        BigDecimal totalStudying = BigDecimal.ZERO;
        BigDecimal totalRecognized = BigDecimal.ZERO;

        LocalDateTime now = LocalDateTime.now();
        List<LedgerCategoryVO> categoryVos = new ArrayList<>();
        Set<Long> activeCategoryIds = new HashSet<>();

        for (Map<String, Object> requirement : requirements) {
            Long categoryId = PortalValueUtils.longVal(requirement, "categoryId");
            if (categoryId == null) {
                continue;
            }
            activeCategoryIds.add(categoryId);
            BigDecimal required = nz(PortalValueUtils.dec(requirement, "requiredCredits"));

            BigDecimal earned = sum(gradeContributions.values(), categoryId, parentById);
            BigDecimal studying = sum(studyingContributions.values(), categoryId, parentById);
            BigDecimal recognized = sum(recognitionContributions.values(), categoryId, parentById);
            BigDecimal gap = maxZero(required.subtract(earned).subtract(recognized));
            BigDecimal projectedGap = maxZero(gap.subtract(studying));
            BigDecimal rate = PortalValueUtils.rate(earned.add(recognized), required);

            totalRequired = totalRequired.add(required);
            totalEarned = totalEarned.add(earned);
            totalStudying = totalStudying.add(studying);
            totalRecognized = totalRecognized.add(recognized);

            LedgerCategoryVO vo = new LedgerCategoryVO();
            vo.setCategoryId(categoryId);
            vo.setCategoryCode(PortalValueUtils.str(requirement, "categoryCode"));
            vo.setCategoryName(PortalValueUtils.str(requirement, "categoryName"));
            vo.setCategoryType(PortalValueUtils.str(requirement, "categoryType"));
            vo.setRequiredCredits(scale2(required));
            vo.setEarnedCredits(scale2(earned));
            vo.setStudyingCredits(scale2(studying));
            vo.setRecognizedCredits(scale2(recognized));
            vo.setGapCredits(scale2(gap));
            vo.setProjectedGapCredits(scale2(projectedGap));
            vo.setCompletionRate(rate);
            categoryVos.add(vo);

            upsertLedger(studentId, programId, categoryId, required, earned, studying, recognized, gap, now);
        }

        // 清理方案中已删除类别的旧缓存
        if (!activeCategoryIds.isEmpty()) {
            ledgerMapper.delete(new LambdaQueryWrapper<StuCreditLedger>()
                    .eq(StuCreditLedger::getStudentId, studentId)
                    .eq(StuCreditLedger::getProgramId, programId)
                    .notIn(StuCreditLedger::getCategoryId, activeCategoryIds));
        }

        BigDecimal graduationRequired = PortalValueUtils.dec(student, "graduationCredits");
        if (graduationRequired.compareTo(BigDecimal.ZERO) <= 0) {
            graduationRequired = nz(PortalValueUtils.dec(program, "totalCredits"));
        }
        BigDecimal totalCompleted = totalEarned.add(totalRecognized);
        BigDecimal graduationGap = maxZero(graduationRequired.subtract(totalCompleted));
        BigDecimal projectedGap = maxZero(graduationGap.subtract(totalStudying));
        BigDecimal completionRate = PortalValueUtils.rate(totalCompleted, totalRequired);

        CreditLedgerVO ledger = new CreditLedgerVO();
        ledger.setStudentId(studentId);
        ledger.setProgramId(programId);
        ledger.setProgramName(programName);
        ledger.setGraduationRequiredCredits(scale2(graduationRequired));
        ledger.setLastCalcTime(now.format(DATE_TIME));
        LedgerSummaryVO summary = new LedgerSummaryVO();
        summary.setRequiredCredits(scale2(totalRequired));
        summary.setEarnedCredits(scale2(totalEarned));
        summary.setStudyingCredits(scale2(totalStudying));
        summary.setRecognizedCredits(scale2(totalRecognized));
        summary.setGapCredits(scale2(graduationGap));
        summary.setProjectedGapCredits(scale2(projectedGap));
        summary.setCompletionRate(completionRate);
        ledger.setSummary(summary);
        ledger.setCategories(categoryVos);

        CreditSummaryVO creditSummary = new CreditSummaryVO();
        creditSummary.setTotalRequired(scale2(totalRequired));
        creditSummary.setTotalEarned(scale2(totalEarned));
        creditSummary.setTotalStudying(scale2(totalStudying));
        creditSummary.setTotalRecognized(scale2(totalRecognized));
        creditSummary.setTotalCompleted(scale2(totalCompleted));
        creditSummary.setTotalGap(scale2(graduationGap));
        creditSummary.setProjectedGap(scale2(projectedGap));
        creditSummary.setCompletionRate(completionRate);
        creditSummary.setGraduationRequired(scale2(graduationRequired));
        creditSummary.setGraduationGap(scale2(graduationGap));
        creditSummary.setExpectedGraduationDate(PortalValueUtils.str(student, "expectedGraduationDate"));
        creditSummary.setMaxStudyEndDate(PortalValueUtils.str(student, "maxStudyEndDate"));
        creditSummary.setStudyStatus(PortalValueUtils.str(student, "studyStatus"));

        return new LedgerResult(ledger, creditSummary);
    }

    /**
     * 某类别自身及全部后代类别的贡献和。
     */
    private BigDecimal sum(Iterable<Contribution> contributions, Long categoryId,
                           Map<Long, Long> parentById) {
        BigDecimal result = BigDecimal.ZERO;
        for (Contribution contribution : contributions) {
            if (contribution.categoryId != null
                    && belongsTo(contribution.categoryId, categoryId, parentById)) {
                result = result.add(contribution.credits);
            }
        }
        return result;
    }

    /**
     * 从子类别沿 parentId 向上找，判断是否属于目标类别。限制 20 层，防止脏数据死循环。
     */
    private boolean belongsTo(Long childCategoryId, Long targetCategoryId, Map<Long, Long> parentById) {
        Long cursor = childCategoryId;
        for (int depth = 0; cursor != null && depth < 20; depth++) {
            if (cursor.equals(targetCategoryId)) {
                return true;
            }
            cursor = parentById.get(cursor);
        }
        return false;
    }

    private void upsertLedger(Long studentId, Long programId, Long categoryId,
                              BigDecimal required, BigDecimal earned, BigDecimal studying,
                              BigDecimal recognized, BigDecimal gap, LocalDateTime now) {
        StuCreditLedger entity = ledgerMapper.selectOne(new LambdaQueryWrapper<StuCreditLedger>()
                .eq(StuCreditLedger::getStudentId, studentId)
                .eq(StuCreditLedger::getProgramId, programId)
                .eq(StuCreditLedger::getCategoryId, categoryId)
                .last("LIMIT 1"));
        if (entity == null) {
            entity = new StuCreditLedger();
            entity.setStudentId(studentId);
            entity.setProgramId(programId);
            entity.setCategoryId(categoryId);
            entity.setVersion(1);
            fillLedger(entity, required, earned, studying, recognized, gap, now);
            ledgerMapper.insert(entity);
        } else {
            fillLedger(entity, required, earned, studying, recognized, gap, now);
            entity.setVersion(entity.getVersion() == null ? 1 : entity.getVersion() + 1);
            ledgerMapper.updateById(entity);
        }
    }

    private void fillLedger(StuCreditLedger entity, BigDecimal required, BigDecimal earned,
                            BigDecimal studying, BigDecimal recognized, BigDecimal gap,
                            LocalDateTime now) {
        entity.setRequiredCredits(scale2(required));
        entity.setEarnedCredits(scale2(earned));
        entity.setStudyingCredits(scale2(studying));
        entity.setRecognizedCredits(scale2(recognized));
        entity.setGapCredits(scale2(gap));
        entity.setLastCalcTime(now);
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal scale2(BigDecimal value) {
        return nz(value).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static BigDecimal maxZero(BigDecimal value) {
        return value.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : value;
    }

    private enum Source { GRADE, STUDYING, RECOGNITION }

    private static final class Contribution {
        private final Long courseId;
        private final Long categoryId;
        private final BigDecimal credits;
        private final Source source;

        private Contribution(Long courseId, Long categoryId, BigDecimal credits, Source source) {
            this.courseId = courseId;
            this.categoryId = categoryId;
            this.credits = nz(credits);
            this.source = source;
        }
    }

    /** 账本 + 学分汇总，供 Controller 的两个端点复用同一次计算。 */
    public record LedgerResult(CreditLedgerVO ledger, CreditSummaryVO summary) {
    }
}