package com.fdzcxy.jwc.academic.grade.controller;

import com.fdzcxy.jwc.academic.grade.dto.GradeDtos;
import com.fdzcxy.jwc.academic.grade.service.GradeChangeService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 成绩修改申请：教师申请，系部初审，教务复审。
 */
@RestController
@RequestMapping("/api/grades/change-applies")
@RequiredArgsConstructor
public class GradeChangeController {

    private static final String STAFF = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER','ADMIN','ACADEMIC','SECRETARY')";

    private final GradeChangeService changeService;

    @GetMapping
    @PreAuthorize(STAFF)
    public Result<PageResult<Map<String, Object>>> applies(@RequestParam(required = false) String status,
                                                           @RequestParam(required = false) Long classId,
                                                           @RequestParam(defaultValue = "1") long pageNum,
                                                           @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(changeService.applies(status, classId, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize(STAFF)
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(changeService.detail(id));
    }

    @PostMapping
    @PreAuthorize(STAFF)
    public Result<Long> apply(@RequestBody @Valid GradeDtos.ChangeApplyDTO dto) {
        return Result.ok(changeService.apply(dto));
    }

    @PostMapping("/{id}/dept-audit")
    @PreAuthorize(STAFF)
    public Result<Void> deptAudit(@PathVariable Long id, @RequestBody @Valid GradeDtos.ChangeAuditDTO dto) {
        changeService.deptAudit(id, dto);
        return Result.ok();
    }

    @PostMapping("/{id}/academic-audit")
    @PreAuthorize(STAFF)
    public Result<Void> academicAudit(@PathVariable Long id, @RequestBody @Valid GradeDtos.ChangeAuditDTO dto) {
        changeService.academicAudit(id, dto);
        return Result.ok();
    }

    @PostMapping("/{id}/withdraw")
    @PreAuthorize(STAFF)
    public Result<Void> withdraw(@PathVariable Long id) {
        changeService.withdraw(id);
        return Result.ok();
    }
}