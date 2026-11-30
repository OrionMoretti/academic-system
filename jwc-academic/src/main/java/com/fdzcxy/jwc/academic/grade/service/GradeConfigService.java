package com.fdzcxy.jwc.academic.grade.service;

import com.fdzcxy.jwc.academic.grade.dto.GradeDtos;
import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 考核方案：四项权重配置。未配置时返回默认 30/20/0/50。
 */
@Service
@RequiredArgsConstructor
public class GradeConfigService {

    private final JdbcTemplate jdbc;
    private final GradeSupport support;

    private static final String[][] DEFAULT_COMPONENTS = {
            {"USUAL", "平时成绩", "30", "100", "1"},
            {"MIDTERM", "半期成绩", "20", "100", "2"},
            {"EXPERIMENT", "实验成绩", "0", "100", "3"},
            {"FINAL", "期末成绩", "50", "100", "4"}
    };

    public Map<String, Object> get(Long classId) {
        support.assertClassAccess(classId);
        Map<String, Object> cls = support.classInfo(classId);
        List<Map<String, Object>> rows = support.list(
                "SELECT id,component_type,component_name,weight,full_score,sort_no,status "
                        + "FROM grade_assess_config WHERE deleted=0 AND class_id=? ORDER BY sort_no,id", classId);
        List<Map<String, Object>> components = new ArrayList<>();
        boolean configured = !rows.isEmpty();
        if (configured) {
            for (Map<String, Object> r : rows) {
                components.add(row(r));
            }
        } else {
            for (String[] d : DEFAULT_COMPONENTS) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", null);
                m.put("componentType", d[0]);
                m.put("componentName", d[1]);
                m.put("weight", new BigDecimal(d[2]));
                m.put("fullScore", new BigDecimal(d[3]));
                m.put("sortNo", Integer.parseInt(d[4]));
                m.put("status", 1);
                components.add(m);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("classId", classId);
        result.put("className", cls.get("class_name"));
        result.put("courseName", cls.get("course_name"));
        result.put("scoreMode", cls.get("score_mode"));
        result.put("configured", configured);
        result.put("components", components);
        return result;
    }

    @Transactional
    public void save(GradeDtos.AssessConfigSaveDTO dto) {
        if (dto.getClassId() == null || dto.getComponents() == null || dto.getComponents().isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "考核方案不能为空");
        }
        support.assertClassAccess(dto.getClassId());
        BigDecimal sum = BigDecimal.ZERO;
        for (GradeDtos.Component c : dto.getComponents()) {
            if (c.getComponentType() == null || c.getWeight() == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "考核分项缺少类型或权重");
            }
            if (c.getWeight().compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(ErrorCode.GRADE_WEIGHT_INVALID);
            }
            sum = sum.add(c.getWeight());
        }
        int expect = support.configInt("grade.weights.sum", 100);
        if (sum.compareTo(new BigDecimal(expect)) != 0) {
            throw new BizException(ErrorCode.GRADE_WEIGHT_INVALID);
        }
        jdbc.update("DELETE FROM grade_assess_config WHERE class_id=? AND deleted=0", dto.getClassId());
        for (GradeDtos.Component c : dto.getComponents()) {
            if (c.getWeight().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            jdbc.update("INSERT INTO grade_assess_config(class_id,component_type,component_name,weight,full_score,"
                            + "sort_no,status,create_by,update_by) VALUES(?,?,?,?,?,?,1,?,?)",
                    dto.getClassId(), c.getComponentType(),
                    c.getComponentName() == null ? c.getComponentType() : c.getComponentName(),
                    c.getWeight(), c.getFullScore() == null ? new BigDecimal("100") : c.getFullScore(),
                    c.getSortNo() == null ? 0 : c.getSortNo(), support.userId(), support.userId());
        }
    }

    /** 供录入/计算服务使用；无配置时返回默认方案。 */
    public List<Map<String, Object>> effectiveConfigs(Long classId) {
        List<Map<String, Object>> rows = support.list(
                "SELECT id,component_type,component_name,weight,full_score,sort_no,status "
                        + "FROM grade_assess_config WHERE deleted=0 AND class_id=? AND status=1 ORDER BY sort_no,id",
                classId);
        if (!rows.isEmpty()) {
            return rows;
        }
        List<Map<String, Object>> defaults = new ArrayList<>();
        for (String[] d : DEFAULT_COMPONENTS) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("component_type", d[0]);
            m.put("component_name", d[1]);
            m.put("weight", new BigDecimal(d[2]));
            m.put("full_score", new BigDecimal(d[3]));
            m.put("sort_no", Integer.parseInt(d[4]));
            defaults.add(m);
        }
        return defaults;
    }

    private Map<String, Object> row(Map<String, Object> r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.get("id"));
        m.put("componentType", r.get("component_type"));
        m.put("componentName", r.get("component_name"));
        m.put("weight", r.get("weight"));
        m.put("fullScore", r.get("full_score"));
        m.put("sortNo", r.get("sort_no"));
        m.put("status", r.get("status"));
        return m;
    }
}