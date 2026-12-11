package com.fdzcxy.jwc.academic.teaching.support;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 教学周次与数据转换工具单元测试。
 *
 * <p>覆盖排课冲突检测依赖的三个纯函数：</p>
 * <ol>
 *   <li>{@link TeachingSupport#weeks(String, int, int)}：ALL/ODD/EVEN/区间/非法格式；</li>
 *   <li>{@link TeachingSupport#overlap(boolean[], boolean[])}：两个周次位图的交集判断；</li>
 *   <li>{@link TeachingSupport#weekText(boolean[])}、{@link TeachingSupport#toCamel(String)} 等展示转换。</li>
 * </ol>
 */
class TeachingSupportTest {

    @Test
    void allWeeksShouldFillInclusiveRange() {
        boolean[] weeks = TeachingSupport.weeks("ALL", 2, 6);

        assertFalse(weeks[1]);
        for (int i = 2; i <= 6; i++) {
            assertTrue(weeks[i], "第 " + i + " 周应为 true");
        }
        assertFalse(weeks[7]);
        assertEquals(30, weeks.length - 1);
    }

    @Test
    void oddAndEvenWeeksShouldFollowParity() {
        boolean[] odd = TeachingSupport.weeks("ODD", 1, 8);
        boolean[] even = TeachingSupport.weeks("EVEN", 1, 8);

        assertTrue(odd[1]);
        assertFalse(odd[2]);
        assertTrue(odd[7]);
        assertFalse(even[1]);
        assertTrue(even[2]);
        assertTrue(even[8]);
    }

    @Test
    void customRangesShouldUnionAndClampToTermBoundary() {
        boolean[] weeks = TeachingSupport.weeks("1-3,8,10-40", 2, 10);

        assertFalse(weeks[1]);
        assertTrue(weeks[2]);
        assertTrue(weeks[3]);
        assertFalse(weeks[4]);
        assertTrue(weeks[8]);
        assertTrue(weeks[10]);
        assertFalse(weeks[11]);
    }

    @Test
    void invalidPatternShouldFallbackToFullRange() {
        boolean[] weeks = TeachingSupport.weeks("not-a-week", 1, 5);

        for (int i = 1; i <= 5; i++) {
            assertTrue(weeks[i]);
        }
    }

    @Test
    void overlapShouldDetectCommonWeekOnly() {
        boolean[] a = TeachingSupport.weeks("1-5", 1, 18);
        boolean[] b = TeachingSupport.weeks("6-10", 1, 18);
        boolean[] c = TeachingSupport.weeks("5-8", 1, 18);

        assertFalse(TeachingSupport.overlap(a, b));
        assertTrue(TeachingSupport.overlap(a, c));
        assertTrue(TeachingSupport.overlap(c, b));
    }

    @Test
    void weekTextShouldCompressContinuousWeeks() {
        boolean[] weeks = TeachingSupport.weeks("1-5,7,9-10", 1, 18);

        assertEquals("1-5,7,9-10", TeachingSupport.weekText(weeks));
        assertEquals("", TeachingSupport.weekText(new boolean[31]));
    }

    @Test
    void camelAndNumericHelpersShouldBeNullSafe() {
        assertEquals("studentNo", TeachingSupport.toCamel("student_no"));
        assertEquals(5, TeachingSupport.asInt("5", 1));
        assertEquals(1, TeachingSupport.asInt("bad", 1));
        assertEquals(5L, TeachingSupport.asLong(5));
        assertEquals(0L, TeachingSupport.asLong("bad", 0L));
        assertEquals(new BigDecimal("1.5"), TeachingSupport.asDecimal("1.5"));
        assertEquals(BigDecimal.ZERO, TeachingSupport.asDecimal("bad"));
    }

    @Test
    void weekOfShouldUseSevenDayWindows() {
        LocalDate termStart = LocalDate.of(2026, 2, 23);

        assertEquals(1, TeachingSupport.weekOf(termStart, LocalDate.of(2026, 2, 23)));
        assertEquals(1, TeachingSupport.weekOf(termStart, LocalDate.of(2026, 3, 1)));
        assertEquals(2, TeachingSupport.weekOf(termStart, LocalDate.of(2026, 3, 2)));
        assertEquals(0, TeachingSupport.weekOf(termStart, LocalDate.of(2026, 2, 22)));
    }
}