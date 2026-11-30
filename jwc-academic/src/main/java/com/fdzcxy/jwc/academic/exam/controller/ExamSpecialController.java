package com.fdzcxy.jwc.academic.exam.controller;

import com.fdzcxy.jwc.academic.exam.dto.ExamDtos;
import com.fdzcxy.jwc.academic.exam.service.ExamSpecialService;
import com.fdzcxy.jwc.academic.exam.support.ExamSupport;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 补考报名、缓考申请与审核接口。
 */
@RestController
@RequestMapping("/api/exams/specials")
@RequiredArgsConstructor
public class ExamSpecialController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final ExamSpecialService specialService;
    private final ExamSupport support;

    @GetMapping("/eligible")
    @PreAuthorize("hasAnyRole('STUDENT','SUPER_ADMIN','ADMIN')")
    public Result<List<Map<String, Object>>> eligible(@RequestParam(defaultValue = "MAKEUP") String applyType) {
        return Result.ok(specialService.eligible(support.studentId(), applyType));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('STUDENT','SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')")
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(required = false) String applyType,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(specialService.page(applyType, status, keyword, pageNum, pageSize));
    }

    @GetMapping("/statistics")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> statistics(@RequestParam(required = false) Long termId) {
        return Result.ok(specialService.statistics(termId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('STUDENT','SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(specialService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('STUDENT','SUPER_ADMIN','ADMIN')")
    public Result<Long> apply(@Valid @RequestBody ExamDtos.SpecialApplyDTO dto) {
        return Result.ok(specialService.apply(dto));
    }

    @PostMapping("/{id}/withdraw")
    @PreAuthorize("hasAnyRole('STUDENT','SUPER_ADMIN','ADMIN')")
    public Result<Void> withdraw(@PathVariable Long id) {
        specialService.withdraw(id);
        return Result.ok();
    }

    @PostMapping("/{id}/audit")
    @PreAuthorize(ADMIN)
    public Result<Void> audit(@PathVariable Long id, @Valid @RequestBody ExamDtos.SpecialAuditDTO dto) {
        specialService.audit(id, dto);
        return Result.ok();
    }

    @PostMapping("/batch-audit")
    @PreAuthorize(ADMIN)
    public Result<Void> batchAudit(@Valid @RequestBody ExamDtos.SpecialBatchAuditDTO dto) {
        specialService.batchAudit(dto);
        return Result.ok();
    }
}