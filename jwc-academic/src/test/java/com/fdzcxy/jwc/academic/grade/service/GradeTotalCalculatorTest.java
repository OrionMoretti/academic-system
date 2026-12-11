package com.fdzcxy.jwc.academic.grade.service;

import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * 总评合成与期中旷考基数单元测试。
 *
 * <p>不启动 Spring，使用 Mockito 模拟 {@link GradeSupport} 的配置读取方法，
 * 验证权重合计、分项缺录、非百分制换算和期中旷考归一化逻辑。</p>
 */
@ExtendWith(MockitoExtension.class)
class GradeTotalCalculatorTest {

    @Mock
    private GradeSupport support;

    @InjectMocks
    private GradeCalculator calculator;

    @Test
    void shouldComposeWeightedTotalAndRoundToInteger() {
        Map<String, Object> usual = config("USUAL", "30", "100", "平时成绩");
        Map<String, Object> fin = config("FINAL", "70", "100", "期末成绩");
        stubWeight(usual, new BigDecimal("30"));
        stubWeight(fin, new BigDecimal("70"));
        when(support.configInt("grade.weights.sum", 100)).thenReturn(100);
        when(support.config("grade.score.integer", "true")).thenReturn("true");

        BigDecimal total = calculator.calcTotal(List.of(usual, fin),
                Map.of("USUAL", new BigDecimal("80"), "FINAL", new BigDecimal("90")));

        assertEquals(new BigDecimal("87"), total);
    }

    @Test
    void shouldScaleComponentWithNonHundredFullScore() {
        Map<String, Object> usual = config("USUAL", "100", "50", "平时成绩");
        stubWeight(usual, new BigDecimal("100"));
        when(support.decimal(new BigDecimal("50"), new BigDecimal("100")))
                .thenReturn(new BigDecimal("50"));
        when(support.configInt("grade.weights.sum", 100)).thenReturn(100);
        when(support.config("grade.score.integer", "true")).thenReturn("true");

        BigDecimal total = calculator.calcTotal(List.of(usual),
                Map.of("USUAL", new BigDecimal("40")));

        assertEquals(new BigDecimal("80"), total);
    }

    @Test
    void missingComponentShouldFailFast() {
        Map<String, Object> fin = config("FINAL", "100", "100", "期末成绩");
        stubWeight(fin, new BigDecimal("100"));
        when(support.str("期末成绩")).thenReturn("期末成绩");

        BizException ex = assertThrows(BizException.class,
                () -> calculator.calcTotal(List.of(fin), Map.of()));

        assertEquals(42278, ex.getCode());
    }

    @Test
    void weightNotHundredShouldFail() {
        Map<String, Object> usual = config("USUAL", "80", "100", "平时成绩");
        stubWeight(usual, new BigDecimal("80"));
        when(support.configInt("grade.weights.sum", 100)).thenReturn(100);

        BizException ex = assertThrows(BizException.class,
                () -> calculator.calcTotal(List.of(usual),
                        Map.of("USUAL", new BigDecimal("90"))));

        assertEquals(42277, ex.getCode());
    }

    @Test
    void midtermAbsentBaseShouldIgnoreFinalAndNormalizeRecordedWeights() {
        Map<String, Object> usual = config("USUAL", "30", "100", "平时成绩");
        Map<String, Object> fin = config("FINAL", "70", "100", "期末成绩");
        when(support.str("USUAL")).thenReturn("USUAL");
        when(support.str("FINAL")).thenReturn("FINAL");
        when(support.decimal(usual.get("weight"), BigDecimal.ZERO)).thenReturn(new BigDecimal("30"));

        BigDecimal base = calculator.midtermAbsentBase(List.of(usual, fin),
                Map.of("USUAL", new BigDecimal("80"), "FINAL", new BigDecimal("90")));

        assertEquals(new BigDecimal("80"), base);
    }

    private Map<String, Object> config(String type, String weight, String fullScore, String name) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("component_type", type);
        row.put("weight", new BigDecimal(weight));
        row.put("full_score", new BigDecimal(fullScore));
        row.put("component_name", name);
        return row;
    }

    private void stubWeight(Map<String, Object> config, BigDecimal weight) {
        when(support.str(config.get("component_type"))).thenReturn((String) config.get("component_type"));
        when(support.decimal(config.get("weight"), BigDecimal.ZERO)).thenReturn(weight);
        when(support.decimal(config.get("full_score"), new BigDecimal("100")))
                .thenReturn((BigDecimal) config.get("full_score"));
    }
}