package com.fdzcxy.jwc.academic.application.controller;

import com.fdzcxy.jwc.academic.application.dto.WorkflowDtos;
import com.fdzcxy.jwc.academic.application.service.WorkflowDefinitionService;
import com.fdzcxy.jwc.academic.application.service.WorkflowEngine;
import com.fdzcxy.jwc.academic.application.support.WorkflowSupport;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 审批流接口：定义、待办/已办、实例、审批操作、台账导出。
 */
@RestController
@RequestMapping("/api/workflow")
public class WorkflowController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final WorkflowDefinitionService definitionService;
    private final WorkflowEngine workflowEngine;
    private final WorkflowSupport support;

    public WorkflowController(WorkflowDefinitionService definitionService, WorkflowEngine workflowEngine,
                              WorkflowSupport support) {
        this.definitionService = definitionService;
        this.workflowEngine = workflowEngine;
        this.support = support;
    }

    @GetMapping("/definitions")
    @PreAuthorize(ADMIN)
    public Result<PageResult<?>> definitions(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String businessType,
                                             @RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") Integer pageNum,
                                             @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.ok(definitionService.page(keyword, businessType, status, pageNum, pageSize));
    }

    @GetMapping("/definitions/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> definitionDetail(@PathVariable Long id) {
        return Result.ok(definitionService.detail(id));
    }

    @PostMapping("/definitions")
    @PreAuthorize(ADMIN)
    public Result<Long> createDefinition(@RequestBody WorkflowDtos.DefinitionSaveDTO dto) {
        return Result.ok(definitionService.save(null, dto));
    }

    @PutMapping("/definitions/{id}")
    @PreAuthorize(ADMIN)
    public Result<Long> updateDefinition(@PathVariable Long id, @RequestBody WorkflowDtos.DefinitionSaveDTO dto) {
        return Result.ok(definitionService.save(id, dto));
    }

    @PostMapping("/definitions/{id}/publish")
    @PreAuthorize(ADMIN)
    public Result<Void> publishDefinition(@PathVariable Long id) {
        definitionService.publish(id);
        return Result.ok();
    }

    @GetMapping("/tasks/todo")
    public Result<List<Map<String, Object>>> todo(@RequestParam(required = false) String businessType,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(defaultValue = "100") Integer limit) {
        List<Map<String, Object>> rows = new ArrayList<>(workflowEngine.todo(limit));
        if (businessType != null && !businessType.isBlank()) {
            rows.removeIf(row -> !businessType.equals(String.valueOf(row.get("businessType"))));
        }
        if (keyword != null && !keyword.isBlank()) {
            rows.removeIf(row -> !String.valueOf(row.get("title")).contains(keyword));
        }
        return Result.ok(rows);
    }

    @GetMapping("/tasks/done")
    public Result<List<Map<String, Object>>> done(@RequestParam(defaultValue = "100") Integer limit) {
        return Result.ok(workflowEngine.done(limit));
    }

    @PostMapping("/tasks/{id}/approve")
    public Result<Map<String, Object>> approve(@PathVariable Long id,
                                               @RequestBody(required = false) WorkflowDtos.ApproveDTO dto) {
        return Result.ok(workflowEngine.approve(id, dto == null ? null : dto.getComment()));
    }

    @PostMapping("/tasks/{id}/reject")
    public Result<Map<String, Object>> reject(@PathVariable Long id,
                                              @RequestBody(required = false) WorkflowDtos.RejectDTO dto) {
        return Result.ok(workflowEngine.reject(id, dto == null ? null : dto.getComment()));
    }

    @PostMapping("/tasks/{id}/transfer")
    public Result<Void> transfer(@PathVariable Long id, @RequestBody WorkflowDtos.TransferDTO dto) {
        workflowEngine.transfer(id, dto.getTargetUserId(), dto.getComment());
        return Result.ok();
    }

    @GetMapping("/instances")
    public Result<PageResult<?>> myInstances(@RequestParam(required = false) String status,
                                             @RequestParam(defaultValue = "1") Integer pageNum,
                                             @RequestParam(defaultValue = "10") Integer pageSize) {
        Map<String, Object> page = workflowEngine.myInstances(status, pageNum, pageSize);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.get("records");
        long total = ((Number) page.get("total")).longValue();
        return Result.ok(PageResult.of(records, total, pageNum, pageSize));
    }

    @GetMapping("/instances/{id}")
    public Result<Map<String, Object>> instanceDetail(@PathVariable Long id) {
        Map<String, Object> detail = workflowEngine.instanceDetail(id);
        assertInstanceReadable(detail);
        return Result.ok(detail);
    }

    @PostMapping("/instances/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable Long id, @RequestBody(required = false) WorkflowDtos.WithdrawDTO dto) {
        workflowEngine.withdraw(id, dto == null ? null : dto.getReason());
        return Result.ok();
    }

    @PostMapping("/instances/{id}/urge")
    public Result<Void> urge(@PathVariable Long id, @RequestBody(required = false) WorkflowDtos.UrgeDTO dto) {
        workflowEngine.urge(id, dto == null ? null : dto.getContent());
        return Result.ok();
    }

    @GetMapping("/instances/{id}/records")
    public Result<List<Map<String, Object>>> records(@PathVariable Long id) {
        Map<String, Object> detail = workflowEngine.instanceDetail(id);
        assertInstanceReadable(detail);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) detail.get("records");
        return Result.ok(records);
    }

    @GetMapping("/instances/export")
    @PreAuthorize(ADMIN)
    public ResponseEntity<byte[]> export() {
        StringBuilder csv = new StringBuilder();
        csv.append("流程编号,标题,业务类型,申请人,状态,提交时间,完成时间\n");
        for (Map<String, Object> row : workflowEngine.adminInstances()) {
            csv.append(csv(row.get("instanceNo"))).append(',')
                    .append(csv(row.get("title"))).append(',')
                    .append(csv(row.get("businessType"))).append(',')
                    .append(csv(row.get("applicantName"))).append(',')
                    .append(csv(row.get("status"))).append(',')
                    .append(csv(row.get("submitTime"))).append(',')
                    .append(csv(row.get("finishTime"))).append('\n');
        }
        byte[] bytes = ("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=workflow-ledger.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(bytes);
    }

    @SuppressWarnings("unchecked")
    private void assertInstanceReadable(Map<String, Object> detail) {
        if (support.isAdmin()) {
            return;
        }
        Long applicantId = WorkflowSupport.asLong(detail.get("applicantId"));
        if (support.userId().equals(applicantId)) {
            return;
        }
        List<Map<String, Object>> tasks = (List<Map<String, Object>>) detail.get("tasks");
        if (tasks != null && tasks.stream().anyMatch(t -> support.userId().equals(WorkflowSupport.asLong(t.get("assigneeId"))))) {
            return;
        }
        throw new BizException(ErrorCode.WORKFLOW_INSTANCE_NOT_FOUND);
    }

    private String csv(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}