package com.fdzcxy.jwc.academic.application.handler;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.entity.ApplicationForm;
import com.fdzcxy.jwc.academic.application.support.BankCrypto;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.mybatis.BaseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 十类申请单 handler 的公共实现。
 *
 * <p>统一处理申请单号、学生/状态/流程 id/时间字段，子类只负责业务字段填充、
 * 展示字段补充和审批通过后的副作用。</p>
 */
public abstract class AbstractApplicationHandler<T extends BaseEntity & ApplicationForm>
        implements ApplicationHandler<T> {

    protected final WorkflowSupport support;
    protected final JdbcTemplate jdbc;
    protected final ObjectMapper objectMapper;
    protected final BankCrypto bankCrypto;

    protected AbstractApplicationHandler(WorkflowSupport support, JdbcTemplate jdbc,
                                         ObjectMapper objectMapper, BankCrypto bankCrypto) {
        this.support = support;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.bankCrypto = bankCrypto;
    }

    protected abstract BaseMapper<T> mapper();

    /** 表名只允许固定常量，避免 SQL 注入。 */
    @Override
    public abstract String tableName();

    @Override
    public Long create(Object dto, Map<String, Object> student) {
        Long studentId = WorkflowSupport.asLong(student.get("id"));
        if (studentId == null) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        assertNoPending(studentId);
        T form = newForm();
        form.setApplyNo(support.applyNo("AP"));
        form.setStudentId(studentId);
        form.setStatus("PENDING");
        form.setApplyTime(LocalDateTime.now());
        fill(form, dto, student);
        mapper().insert(form);
        return form.getId();
    }

    /** 同一学生同一类型只允许一条 PENDING，减少重复申请。 */
    public void assertNoPending(Long studentId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + tableName() + " WHERE deleted = 0 AND student_id = ? AND status = 'PENDING'",
                Long.class, studentId);
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.APPLICATION_PENDING_EXISTS);
        }
    }

    public T getForm(Long id) {
        T form = mapper().selectById(id);
        if (form == null || Integer.valueOf(1).equals(form.getDeleted())) {
            throw new BizException(ErrorCode.APPLICATION_NOT_FOUND);
        }
        return form;
    }

    /** 校验申请单属于当前学生。 */
    public T getOwnForm(Long id) {
        T form = getForm(id);
        if (!support.studentId().equals(form.getStudentId())) {
            throw new BizException(ErrorCode.APPLICATION_NOT_FOUND);
        }
        return form;
    }

    public void updateWfInstance(Long id, Long wfInstanceId) {
        jdbc.update("UPDATE " + tableName() + " SET wf_instance_id = ? WHERE id = ?", wfInstanceId, id);
    }

    public void updateStatus(Long id, String status, LocalDateTime finishTime) {
        jdbc.update("UPDATE " + tableName() + " SET status = ?, finish_time = ? WHERE id = ?",
                status, finishTime, id);
    }

    public Map<String, Object> detail(Long id) {
        T form = getForm(id);
        @SuppressWarnings("unchecked")
        Map<String, Object> row = objectMapper.convertValue(form, Map.class);
        enrich(row);
        return row;
    }

    public Map<String, Object> page(String status, Integer pageNum, Integer pageSize) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder(" WHERE deleted = 0 ");
        if (!support.isAdmin()) {
            where.append(" AND student_id = ? ");
            args.add(support.studentId());
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND status = ? ");
            args.add(status);
        }
        String countSql = "SELECT COUNT(*) FROM " + tableName() + where;
        String dataSql = "SELECT * FROM " + tableName() + where + " ORDER BY apply_time DESC, id DESC";
        Map<String, Object> page = support.page(countSql, dataSql, args, pageNum, pageSize);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.get("records");
        for (Map<String, Object> row : records) {
            enrich(row);
        }
        return page;
    }

    /** 当前登录学生的跨类型申请（供 ApplicationService 合并）。 */
    public List<Map<String, Object>> myRecent(int limit) {
        Long studentId = support.studentId();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM " + tableName() + " WHERE deleted = 0 AND student_id = ? "
                        + "ORDER BY apply_time DESC, id DESC LIMIT " + Math.max(1, Math.min(limit, 100)),
                studentId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> mapped = WorkflowSupport.camel(row);
            mapped.put("type", type());
            mapped.put("typeName", displayName());
            enrich(mapped);
            result.add(mapped);
        }
        return result;
    }

    /** 供工作流引擎按实例找业务单使用。 */
    public T findByInstanceId(Long instanceId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id FROM " + tableName() + " WHERE deleted = 0 AND wf_instance_id = ? LIMIT 1", instanceId);
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.APPLICATION_NOT_FOUND);
        }
        return getForm(WorkflowSupport.asLong(rows.get(0).get("id")));
    }

    protected String studentName(Map<String, Object> student) {
        return WorkflowSupport.str(student.get("studentName"));
    }

    protected String str(Object value) {
        return WorkflowSupport.str(value);
    }

    protected Long asLong(Object value) {
        return WorkflowSupport.asLong(value);
    }

    protected Map<String, Object> empty() {
        return new LinkedHashMap<>();
    }

    /** 学籍异动写专业班级历史：旧记录置历史，新记录置当前。 */
    protected void recordMajorHistory(Long studentId, Long majorId, Long directionId, Long classId,
                                      Long termId, String changeType, Long refId, String remark) {
        jdbc.update("UPDATE stu_major_history SET status=0, end_term_id=? "
                + "WHERE deleted=0 AND student_id=? AND status=1", termId, studentId);
        jdbc.update("INSERT INTO stu_major_history(student_id,major_id,direction_id,class_id,start_term_id,"
                        + "change_type,change_ref_id,status,remark) VALUES(?,?,?,?,?,?,?,1,?)",
                studentId, majorId, directionId, classId, termId, changeType, refId, remark);
    }
}