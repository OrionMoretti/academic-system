package com.fdzcxy.jwc.academic.portal.service;

import com.fdzcxy.jwc.academic.mapper.PortalQueryMapper;
import com.fdzcxy.jwc.academic.portal.support.PortalValueUtils;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 培养方案定位器。规则：
 * 1) 专业+年级+学习形式匹配；
 * 2) 有方向方案优先于专业通用方案；
 * 3) 同优先级取版本号最大的已发布方案；
 * 4) 只取当前学期已生效的方案。
 */
@Service
@RequiredArgsConstructor
public class ProgramResolver {

    private final PortalQueryMapper portalQueryMapper;

    public Map<String, Object> resolve(Map<String, Object> student, Map<String, Object> currentTerm) {
        Long majorId = PortalValueUtils.longVal(student, "majorId");
        Long directionId = PortalValueUtils.longVal(student, "directionId");
        Integer gradeYear = PortalValueUtils.intVal(student, "gradeYear");
        String studyForm = PortalValueUtils.str(student, "studyForm");
        Long currentTermId = currentTerm == null ? 0L : PortalValueUtils.longVal(currentTerm, "termId");
        if (currentTermId == null) {
            currentTermId = 0L;
        }
        Map<String, Object> program = portalQueryMapper.selectProgram(
                majorId, directionId, gradeYear, studyForm, currentTermId);
        if (program == null) {
            throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        }
        return program;
    }
}