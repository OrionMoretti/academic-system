package com.fdzcxy.jwc.academic.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.academic.application.entity.ApplicationForm;
import com.fdzcxy.jwc.academic.application.handler.AbstractApplicationHandler;
import com.fdzcxy.jwc.academic.application.handler.ApplicationHandler;
import com.fdzcxy.jwc.academic.application.handler.ApplicationHandlerRegistry;
import com.fdzcxy.jwc.academic.application.support.CertificatePdfService;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 十类申请的通用业务门面。
 *
 * <p>Controller 只认 {@code type}，具体表、DTO、资格校验都交给对应 handler；
 * 审批流实例由 WorkflowEngine 创建，二者通过 business_type + business_id 关联。</p>
 */
@Service
public class ApplicationService {

    private final ApplicationHandlerRegistry registry;
    private final WorkflowEngine workflowEngine;
    private final WorkflowSupport support;
    private final ObjectMapper objectMapper;
    private final CertificatePdfService certificatePdfService;
    private final JdbcTemplate jdbc;

    public ApplicationService(ApplicationHandlerRegistry registry, WorkflowEngine workflowEngine,
                              WorkflowSupport support, ObjectMapper objectMapper,
                              CertificatePdfService certificatePdfService, JdbcTemplate jdbc) {
        this.registry = registry;
        this.workflowEngine = workflowEngine;
        this.support = support;
        this.objectMapper = objectMapper;
        this.certificatePdfService = certificatePdfService;
        this.jdbc = jdbc;
    }

    /** 申请类型列表，供前端渲染申请中心。 */
    public List<Map<String, Object>> types() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ApplicationHandler<?> handler : registry.all().values()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("type", handler.type());
            row.put("name", handler.displayName());
            result.add(row);
        }
        return result;
    }

    /** 分页：学生只看到本人，管理员看到全部。 */
    public Map<String, Object> page(String type, String status, Integer pageNum, Integer pageSize) {
        AbstractApplicationHandler<?> handler = handler(type);
        Map<String, Object> page = handler.page(status, pageNum, pageSize);
        page.put("type", type);
        page.put("typeName", handler.displayName());
        return page;
    }

    /** 详情：非管理员只能看本人申请。 */
    public Map<String, Object> detail(String type, Long id) {
        AbstractApplicationHandler<?> handler = handler(type);
        assertReadable(handler, id);
        Map<String, Object> detail = handler.detail(id);
        detail.put("type", type);
        detail.put("typeName", handler.displayName());
        return detail;
    }

    /** 提交：先落业务单，再启动两节点审批流。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submit(String type, Map<String, Object> body) {
        AbstractApplicationHandler<?> handler = handler(type);
        if (body == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "申请内容不能为空");
        }
        Object dto = objectMapper.convertValue(body, handler.dtoClass());
        Map<String, Object> student = support.student();
        Long businessId = handler.create(dto, student);
        Long instanceId = workflowEngine.submit(type, businessId, handler.displayName());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", businessId);
        result.put("wfInstanceId", instanceId);
        result.put("type", type);
        result.put("status", "PENDING");
        return result;
    }

    /** 撤回：仅申请人且流程仍处于首节点未审批时可用。 */
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(String type, Long id, String reason) {
        AbstractApplicationHandler<?> handler = handler(type);
        ApplicationForm form = handler.getForm(id);
        if (!support.isAdmin() && !support.studentId().equals(form.getStudentId())) {
            throw new BizException(ErrorCode.APPLICATION_NOT_FOUND);
        }
        if (form.getWfInstanceId() == null) {
            throw new BizException(ErrorCode.APPLICATION_STATUS_INVALID, "申请尚未进入流程");
        }
        workflowEngine.withdraw(form.getWfInstanceId(), reason);
    }

    /** 兼容旧草稿：未进入流程的申请直接置为已撤回。 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String type, Long id) {
        AbstractApplicationHandler<?> handler = handler(type);
        ApplicationForm form = handler.getForm(id);
        if (!support.isAdmin() && !support.studentId().equals(form.getStudentId())) {
            throw new BizException(ErrorCode.APPLICATION_NOT_FOUND);
        }
        if (form.getWfInstanceId() != null) {
            throw new BizException(ErrorCode.APPLICATION_STATUS_INVALID, "已进入流程的申请请使用撤回");
        }
        handler.updateStatus(id, "WITHDRAWN", LocalDateTime.now());
    }

    /** 我的全部申请（跨 10 种类型，按提交时间倒序）。 */
    public List<Map<String, Object>> my(Integer limit) {
        int size = limit == null ? 100 : Math.max(1, Math.min(limit, 200));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ApplicationHandler<?> handler : registry.all().values()) {
            if (support.isAdmin()) {
                continue;
            }
            rows.addAll(((AbstractApplicationHandler<?>) handler).myRecent(size));
        }
        rows.sort(Comparator.comparing((Map<String, Object> r) -> String.valueOf(r.get("applyTime"))).reversed());
        return rows.size() > size ? rows.subList(0, size) : rows;
    }

    /** 教务审批中心待办，跨类型。 */
    public List<Map<String, Object>> todo(Integer limit) {
        return workflowEngine.todo(limit == null ? 100 : limit);
    }

    /** 申请量/办结率/平均办理时长。 */
    public Map<String, Object> statistics() {
        long total = 0;
        long pending = 0;
        long approved = 0;
        long rejected = 0;
        long finished = 0;
        double days = 0;
        int dayCount = 0;
        for (ApplicationHandler<?> handler : registry.all().values()) {
            String table = handler.tableName();
            total += count("SELECT COUNT(*) FROM " + table + " WHERE deleted=0");
            pending += count("SELECT COUNT(*) FROM " + table + " WHERE deleted=0 AND status='PENDING'");
            approved += count("SELECT COUNT(*) FROM " + table + " WHERE deleted=0 AND status='APPROVED'");
            rejected += count("SELECT COUNT(*) FROM " + table + " WHERE deleted=0 AND status='REJECTED'");
            finished += count("SELECT COUNT(*) FROM " + table
                    + " WHERE deleted=0 AND status IN ('APPROVED','REJECTED')");
            Double avg = jdbc.queryForObject("SELECT AVG(DATEDIFF(finish_time, apply_time)) FROM " + table
                    + " WHERE deleted=0 AND finish_time IS NOT NULL", Double.class);
            if (avg != null) {
                days += avg;
                dayCount++;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("pending", pending);
        result.put("approved", approved);
        result.put("rejected", rejected);
        result.put("finished", finished);
        result.put("completionRate", total == 0 ? 0 : Math.round(finished * 10000.0 / total) / 100.0);
        result.put("avgHandleDays", dayCount == 0 ? 0 : Math.round(days / dayCount * 100.0) / 100.0);
        return result;
    }

    /** 证明打印 PDF，仅证明打印类型可调用。 */
    public byte[] certificateFile(Long id) {
        AbstractApplicationHandler<?> handler = handler("CERTIFICATE_PRINT");
        ApplicationForm form = handler.getForm(id);
        if (!support.isAdmin() && !support.studentId().equals(form.getStudentId())) {
            throw new BizException(ErrorCode.APPLICATION_NOT_FOUND);
        }
        return certificatePdfService.generate(id);
    }

    private AbstractApplicationHandler<?> handler(String type) {
        ApplicationHandler<?> handler = registry.all().get(type == null ? "" : type.toUpperCase());
        if (!(handler instanceof AbstractApplicationHandler<?> abstractHandler)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的申请类型：" + type);
        }
        return abstractHandler;
    }

    private void assertReadable(AbstractApplicationHandler<?> handler, Long id) {
        ApplicationForm form = handler.getForm(id);
        if (!support.isAdmin() && !support.studentId().equals(form.getStudentId())) {
            throw new BizException(ErrorCode.APPLICATION_NOT_FOUND);
        }
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }
}