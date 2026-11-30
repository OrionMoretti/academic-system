package com.fdzcxy.jwc.academic.grade.controller;

import com.fdzcxy.jwc.academic.grade.dto.GradeDtos;
import com.fdzcxy.jwc.academic.grade.service.GradeAuditService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 成绩提交批次的两级审核（系部初审、教务复审）。
 */
@RestController
@RequestMapping("/api/grades/batches")
@RequiredArgsConstructor
public class GradeAuditController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final GradeAuditService auditService;

    @GetMapping
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> batches(@RequestParam(required = false) String status,
                                                           @RequestParam(required = false) Long termId,
                                                           @RequestParam(required = false) Long classId,
                                                           @RequestParam(defaultValue = "1") long pageNum,
                                                           @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(auditService.batches(status, termId, classId, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(auditService.batchDetail(id));
    }

    @PostMapping("/{id}/dept-audit")
    @PreAuthorize(ADMIN)
    public Result<Void> deptAudit(@PathVariable Long id, @RequestBody(required = false) GradeDtos.AuditDTO dto) {
        auditService.deptAudit(id, dto == null ? new GradeDtos.AuditDTO() : dto);
        return Result.ok();
    }

    @PostMapping("/{id}/academic-audit")
    @PreAuthorize(ADMIN)
    public Result<Void> academicAudit(@PathVariable Long id, @RequestBody(required = false) GradeDtos.AuditDTO dto) {
        auditService.academicAudit(id, dto == null ? new GradeDtos.AuditDTO() : dto);
        return Result.ok();
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize(ADMIN)
    public Result<Void> reject(@PathVariable Long id, @RequestBody @Valid GradeDtos.AuditDTO dto) {
        auditService.reject(id, dto);
        return Result.ok();
    }

    @GetMapping("/{id}/export")
    @PreAuthorize(ADMIN)
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        List<Map<String, Object>> rows = auditService.export(id);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("学号,姓名,课程,总评,等级,绩点,是否及格\n");
        for (Map<String, Object> row : rows) {
            sb.append(csv(row.get("studentNo"))).append(',')
                    .append(csv(row.get("studentName"))).append(',')
                    .append(csv(row.get("courseName"))).append(',')
                    .append(csv(row.get("totalScore"))).append(',')
                    .append(csv(row.get("levelResult"))).append(',')
                    .append(csv(row.get("gradePoint"))).append(',')
                    .append(csv(row.get("isPass"))).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=grade-batch.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String csv(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value).replace("\"", "\"\"");
        return text.contains(",") || text.contains("\"") || text.contains("\n")
                ? "\"" + text + "\"" : text;
    }
}