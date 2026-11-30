package com.fdzcxy.jwc.academic.grade.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 成绩计算器边界测试：百分制绩点、五级制绩点、补考档案成绩、两级制不计绩点。
 * 本测试不依赖 Spring 容器与数据库，构造器传 null 的 GradeSupport 仅用于纯函数断言。
 */
class GradeCalculatorTest {

    private final GradeCalculator calculator = new GradeCalculator(null);

    @Test
    void hundredScorePointBoundary() {
        assertEquals(new BigDecimal("0"), calculator.pointOfScore(new BigDecimal("59")));
        assertEquals(new BigDecimal("1.00"), calculator.pointOfScore(new BigDecimal("60")));
        assertEquals(new BigDecimal("4.00"), calculator.pointOfScore(new BigDecimal("90")));
        assertEquals(new BigDecimal("5.00"), calculator.pointOfScore(new BigDecimal("100")));
    }

    @Test
    void levelPointMapping() {
        assertEquals(new BigDecimal("4.5"), calculator.pointOfLevel("EXCELLENT"));
        assertEquals(new BigDecimal("3.5"), calculator.pointOfLevel("GOOD"));
        assertEquals(new BigDecimal("2.5"), calculator.pointOfLevel("MEDIUM"));
        assertEquals(new BigDecimal("1.5"), calculator.pointOfLevel("PASS"));
        assertEquals(new BigDecimal("0"), calculator.pointOfLevel("FAIL"));
    }

    @Test
    void twoLevelModeHasNoPoint() {
        assertEquals(new BigDecimal("0"), calculator.point("TWO_LEVEL", null, "QUALIFIED"));
        assertEquals(new BigDecimal("0"), calculator.point("TWO_LEVEL", null, "UNQUALIFIED"));
    }

    @Test
    void makeupArchiveScore() {
        assertEquals(new BigDecimal("64.00"), calculator.archive("MAKEUP", new BigDecimal("68"), true));
        assertEquals(new BigDecimal("60.00"), calculator.archive("MAKEUP", new BigDecimal("60"), true));
        assertEquals(new BigDecimal("55"), calculator.archive("MAKEUP", new BigDecimal("55"), false));
        assertEquals(new BigDecimal("82"), calculator.archive("NORMAL", new BigDecimal("82"), true));
    }
}