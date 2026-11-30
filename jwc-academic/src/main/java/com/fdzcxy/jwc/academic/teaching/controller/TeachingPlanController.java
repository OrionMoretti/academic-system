package com.fdzcxy.jwc.academic.teaching.controller;

import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.service.TeachingPlanService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 模块 3 开课计划接口。教务/秘书维护，教师只读由其他端口提供。
 */
@RestController
@RequestMapping("/api/teaching/plans")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
public class TeachingPlanController {

    private final TeachingPlanService planService;

    @GetMapping
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize,
                                                        @RequestParam(required = false) Long termId,
                                                        @RequestParam(required = false) Long deptId,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) String keyword) {
        return Result.ok(planService.page(termId, deptId, status, keyword, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(planService.detail(id));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody TeachingDtos.PlanSaveDTO dto) {
        return Result.ok(planService.create(dto));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody TeachingDtos.PlanSaveDTO dto) {
        planService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        planService.delete(id);
        return Result.ok();
    }

    @PostMapping("/{id}/submit")
    public Result<Void> submit(@PathVariable Long id) {
        planService.submit(id);
        return Result.ok();
    }

    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable Long id) {
        planService.approve(id);
        return Result.ok();
    }

    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @RequestBody(required = false) TeachingDtos.ReasonDTO dto) {
        planService.reject(id, dto == null ? null : dto.getReason());
        return Result.ok();
    }

    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        planService.cancel(id);
        return Result.ok();
    }

    @PostMapping("/copy")
    public Result<Integer> copy(@Valid @RequestBody TeachingDtos.PlanCopyDTO dto) {
        return Result.ok(planService.copy(dto));
    }

    @PostMapping("/{id}/generate-classes")
    public Result<Integer> generateClasses(@PathVariable Long id,
                                           @RequestBody(required = false) TeachingDtos.GenerateClassesDTO dto) {
        return Result.ok(planService.generateClasses(id, dto == null ? new TeachingDtos.GenerateClassesDTO() : dto));
    }
}