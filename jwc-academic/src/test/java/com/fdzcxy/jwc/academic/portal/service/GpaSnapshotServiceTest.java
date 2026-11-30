package com.fdzcxy.jwc.academic.portal.service;

import com.fdzcxy.jwc.academic.entity.StuGpaSnapshot;
import com.fdzcxy.jwc.academic.mapper.PortalQueryMapper;
import com.fdzcxy.jwc.academic.mapper.StuGpaSnapshotMapper;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.StudyProgressVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * GPA 快照单元测试。
 *
 * <p>验证三个关键口径：</p>
 * <ol>
 *   <li>GPA = Σ(grade_point × credit) / Σcredit，保留 2 位；</li>
 *   <li>两级制课程不计入分子和分母（P0-02 默认）；</li>
 *   <li>累计快照的 term_id 落 0，避免 NULL 与默认值 0 造成唯一键冲突。</li>
 * </ol>
 *
 * <p>测试不启动 Spring 容器，用 Mockito 模拟 Mapper，保证在无数据库环境下也能跑。</p>
 */
@ExtendWith(MockitoExtension.class)
class GpaSnapshotServiceTest {

    @Mock
    private PortalQueryMapper portalQueryMapper;

    @Mock
    private StuGpaSnapshotMapper gpaSnapshotMapper;

    @InjectMocks
    private GpaSnapshotService gpaSnapshotService;

    @Test
    void shouldCalculateGpaAndExcludeTwoLevelCourse() {
        Map<String, Object> student = new HashMap<>();
        student.put("studentId", 1L);
        student.put("studyStatus", "ENROLLED");

        Map<String, Object> currentTerm = new HashMap<>();
        currentTerm.put("termId", 2L);
        currentTerm.put("termNo", 2);
        currentTerm.put("termName", "2022-2023-1");

        List<Map<String, Object>> grades = new ArrayList<>();
        // 59 分绩点 0；60 分绩点 1；90 分绩点 4；100 分绩点 5。每门 4 学分。
        grades.add(grade(1L, "59.00", "0.00", 4, "2022-2023-1", "2022-2023"));
        grades.add(grade(2L, "60.00", "1.00", 4, "2022-2023-1", "2022-2023"));
        grades.add(grade(2L, "90.00", "4.00", 4, "2022-2023-1", "2022-2023"));
        grades.add(grade(1L, "100.00", "5.00", 4, "2022-2023-1", "2022-2023"));
        // 两级制课程：即使有成绩，也不能进入 GPA 分子/分母。
        Map<String, Object> twoLevel = grade(5L, "85.00", "0.00", 3, "2022-2023-2", "2022-2023");
        twoLevel.put("scoreMode", "TWO_LEVEL");
        grades.add(twoLevel);

        when(portalQueryMapper.selectGpaGrades(1L)).thenReturn(grades);
        when(portalQueryMapper.selectWarning(1L)).thenReturn(null);
        when(gpaSnapshotMapper.selectOne(any())).thenReturn(null);

        StudyProgressVO result = gpaSnapshotService.getOrRebuild(student, currentTerm);

        // (0+1+4+5)*4 / 16 = 40/16 = 2.50；两级制 3 学分被排除。
        assertEquals(new BigDecimal("2.50"), result.getCumulativeGpa());
        assertEquals(new BigDecimal("16.00"), result.getCumulativeCredits());
        assertEquals(new BigDecimal("40.00"), result.getCumulativeGradePoints());
        assertEquals(new BigDecimal("2.50"), result.getTermGpa());
        assertEquals(new BigDecimal("8.00"), result.getTermCredits());
        assertEquals(2, result.getTermHistory().size());
        assertNull(result.getWarning().getWarnType());
        assertEquals(false, result.getWarning().getHasWarning());

        ArgumentCaptor<StuGpaSnapshot> captor = ArgumentCaptor.forClass(StuGpaSnapshot.class);
        verify(gpaSnapshotMapper, org.mockito.Mockito.atLeastOnce()).insert(captor.capture());
        List<StuGpaSnapshot> inserted = captor.getAllValues();
        StuGpaSnapshot cumulative = inserted.stream()
                .filter(item -> "CUMULATIVE".equals(item.getStatType()))
                .findFirst()
                .orElseThrow();
        assertEquals(0L, cumulative.getTermId());
        assertEquals("ALL", cumulative.getAcademicYear());
        assertEquals(new BigDecimal("2.50"), cumulative.getGpa());
    }

    @Test
    void shouldReturnNullGpaWhenNoEffectiveCredits() {
        Map<String, Object> student = new HashMap<>();
        student.put("studentId", 2L);

        when(portalQueryMapper.selectGpaGrades(2L)).thenReturn(List.of());
        when(portalQueryMapper.selectWarning(2L)).thenReturn(null);

        StudyProgressVO result = gpaSnapshotService.getOrRebuild(student, null);

        assertNull(result.getTermGpa());
        assertNull(result.getCumulativeGpa());
        assertEquals(new BigDecimal("0.00"), result.getCumulativeCredits());
    }

    private Map<String, Object> grade(Long termId, String totalScore, String gradePoint,
                                      int credit, String termName, String academicYear) {
        Map<String, Object> row = new HashMap<>();
        row.put("termId", termId);
        row.put("totalScore", new BigDecimal(totalScore));
        row.put("gradePoint", new BigDecimal(gradePoint));
        row.put("credit", new BigDecimal(credit));
        row.put("scoreMode", "HUNDRED");
        row.put("termName", termName);
        row.put("academicYear", academicYear);
        return row;
    }
}