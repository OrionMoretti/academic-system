package com.fdzcxy.jwc.academic.grade.service;

import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 成绩计算器：总评合成、绩点、等级成绩、档案成绩、期中旷考口径。
 * 所有计算使用 BigDecimal，禁止 double。
 */
@Component
@RequiredArgsConstructor
public class GradeCalculator {

    private static final Map<String, BigDecimal> LEVEL_POINT = new LinkedHashMap<>();

    static {
        LEVEL_POINT.put("EXCELLENT", new BigDecimal("4.5"));
        LEVEL_POINT.put("GOOD", new BigDecimal("3.5"));
        LEVEL_POINT.put("MEDIUM", new BigDecimal("2.5"));
        LEVEL_POINT.put("PASS", new BigDecimal("1.5"));
        LEVEL_POINT.put("FAIL", BigDecimal.ZERO);
    }

    private final GradeSupport support;

    /** 总评 = Σ(分项分×权重)/100；缺分项或越界抛业务异常。 */
    public BigDecimal calcTotal(List<Map<String, Object>> configs, Map<String, BigDecimal> components) {
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        for (Map<String, Object> cfg : configs) {
            BigDecimal weight = support.decimal(cfg.get("weight"), BigDecimal.ZERO);
            if (weight.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            String type = support.str(cfg.get("component_type"));
            BigDecimal full = support.decimal(cfg.get("full_score"), new BigDecimal("100"));
            BigDecimal score = components.get(type);
            if (score == null) {
                throw new BizException(ErrorCode.GRADE_COMPONENT_MISSING,
                        "分项成绩未录入：" + support.str(cfg.get("component_name")));
            }
            if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(full) > 0) {
                throw new BizException(ErrorCode.BIZ_RULE,
                        "分项成绩超出范围：" + support.str(cfg.get("component_name")));
            }
            if (full.compareTo(new BigDecimal("100")) != 0) {
                score = score.multiply(new BigDecimal("100"))
                        .divide(full, 4, RoundingMode.HALF_UP);
            }
            sum = sum.add(score.multiply(weight));
            weightSum = weightSum.add(weight);
        }
        int expect = support.configInt("grade.weights.sum", 100);
        if (weightSum.compareTo(new BigDecimal(expect)) != 0) {
            throw new BizException(ErrorCode.GRADE_WEIGHT_INVALID);
        }
        BigDecimal total = sum.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        return support.config("grade.score.integer", "true").equalsIgnoreCase("true")
                ? total.setScale(0, RoundingMode.HALF_UP)
                : total.setScale(1, RoundingMode.HALF_UP);
    }

    /** 百分制绩点：成绩/10-5，小于 1 按 0。 */
    public BigDecimal pointOfScore(BigDecimal score) {
        if (score == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal point = score.divide(BigDecimal.TEN, 2, RoundingMode.HALF_UP)
                .subtract(new BigDecimal("5"));
        return point.compareTo(BigDecimal.ONE) < 0 ? BigDecimal.ZERO : point;
    }

    /** 等级成绩绩点。 */
    public BigDecimal pointOfLevel(String level) {
        return LEVEL_POINT.getOrDefault(level == null ? "" : level, BigDecimal.ZERO);
    }

    public boolean isPass(String scoreMode, BigDecimal total, String level) {
        if ("TWO_LEVEL".equals(scoreMode)) {
            return "QUALIFIED".equals(level);
        }
        if ("FIVE_LEVEL".equals(scoreMode)) {
            return !"FAIL".equals(level) && level != null && !level.isBlank();
        }
        BigDecimal pass = support.configDecimal("grade.pass_score", new BigDecimal("60"));
        return total != null && total.compareTo(pass) >= 0;
    }

    public BigDecimal point(String scoreMode, BigDecimal total, String level) {
        if ("TWO_LEVEL".equals(scoreMode)) {
            return BigDecimal.ZERO;
        }
        if ("FIVE_LEVEL".equals(scoreMode)) {
            return pointOfLevel(level);
        }
        return pointOfScore(total);
    }

    /** 档案成绩：补考及格=(原始-60)/2+60；补考不及格=原始；其它=总评。 */
    public BigDecimal archive(String recordType, BigDecimal raw, boolean pass) {
        if (raw == null) {
            return null;
        }
        if ("MAKEUP".equals(recordType) && pass) {
            return raw.subtract(new BigDecimal("60")).divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP)
                    .add(new BigDecimal("60"));
        }
        return raw;
    }

    /**
     * 期中/阶段考旷考的过程总评基数：只取已录分项（不含期末），按已录分项权重归一化。
     */
    public BigDecimal midtermAbsentBase(List<Map<String, Object>> configs, Map<String, BigDecimal> components) {
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        for (Map<String, Object> cfg : configs) {
            String type = support.str(cfg.get("component_type"));
            if ("FINAL".equals(type)) {
                continue;
            }
            BigDecimal weight = support.decimal(cfg.get("weight"), BigDecimal.ZERO);
            BigDecimal score = components.get(type);
            if (weight.compareTo(BigDecimal.ZERO) > 0 && score != null) {
                sum = sum.add(score.multiply(weight));
                weightSum = weightSum.add(weight);
            }
        }
        if (weightSum.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(0, RoundingMode.HALF_UP);
        }
        return sum.divide(weightSum, 2, RoundingMode.HALF_UP).setScale(0, RoundingMode.HALF_UP);
    }
}