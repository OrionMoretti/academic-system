package com.fdzcxy.jwc.academic.teaching.controller;

import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.service.TeachingAdjustService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 模块 3 调课/停课接口。教师提交/撤回，教务与系部审批。
 */
@RestController
@RequestMapping("/api/teaching/adjusts")
@RequiredArgsConstructor
public class AdjustController {

    private final TeachingAdjustService adjustService;
    private final JdbcTemplate jdbc;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER')")
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize,
                                                        @RequestParam(required = false) Long termId,
                                                        @RequestParam(required = false) Long classId,
                                                        @RequestParam(required = false) String status) {
        Long applicantId = null;
        java.util.List<String> roles = SecurityUtils.getLoginUser().getRoles();
        boolean admin = roles != null && roles.stream().anyMatch(r ->
                "SUPER_ADMIN".equals(r) || "ACADEMIC_ADMIN".equals(r) || "DEPT_SECRETARY".equals(r));
        if (!admin) {
            applicantId = teacherId();
        }
        return Result.ok(adjustService.page(termId, classId, status, applicantId, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(adjustService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('TEACHER')")
    public Result<Long> apply(@Valid @RequestBody TeachingDtos.AdjustApplyDTO dto) {
        return Result.ok(adjustService.apply(dto));
    }

    @PostMapping("/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable Long id) {
        adjustService.withdraw(id);
        return Result.ok();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> approve(@PathVariable Long id, @RequestBody(required = false) TeachingDtos.ApproveDTO dto) {
        adjustService.approve(id, dto == null ? null : dto.getComment());
        return Result.ok();
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> reject(@PathVariable Long id, @RequestBody(required = false) TeachingDtos.ApproveDTO dto) {
        adjustService.reject(id, dto == null ? null : dto.getComment());
        return Result.ok();
    }

    @GetMapping("/options")
    public Result<List<Map<String, Object>>> options() {
        return Result.ok(List.of());
    }

    private Long teacherId() {
        List<Long> ids = jdbc.queryForList("SELECT id FROM base_teacher WHERE deleted=0 AND user_id=?",
                Long.class, SecurityUtils.getUserId());
        if (ids.isEmpty()) {
            throw new com.fdzcxy.jwc.common.exception.BizException(com.fdzcxy.jwc.common.api.ErrorCode.TEACHER_NOT_FOUND);
        }
        return ids.get(0);
    }
}