package com.fdzcxy.jwc.academic.teaching.controller;

import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.service.ClassroomBorrowService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 模块 3 教室借用接口：教师申请、教务/系部审批、冲突检测与使用日历。
 */
@RestController
@RequestMapping("/api/teaching/borrows")
@RequiredArgsConstructor
public class BorrowController {

    private final ClassroomBorrowService borrowService;
    private final JdbcTemplate jdbc;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER')")
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize,
                                                        @RequestParam(required = false) Long deptId,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) String keyword) {
        Long applicantId = null;
        List<String> roles = SecurityUtils.getLoginUser().getRoles();
        boolean admin = roles != null && roles.stream().anyMatch(r ->
                "SUPER_ADMIN".equals(r) || "ACADEMIC_ADMIN".equals(r) || "DEPT_SECRETARY".equals(r));
        if (!admin) {
            applicantId = teacherId();
        }
        return Result.ok(borrowService.page(deptId, status, applicantId, keyword, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(borrowService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Long> apply(@Valid @RequestBody TeachingDtos.BorrowSaveDTO dto) {
        return Result.ok(borrowService.apply(dto));
    }

    @PostMapping("/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable Long id) {
        borrowService.withdraw(id);
        return Result.ok();
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> approve(@PathVariable Long id, @RequestBody(required = false) TeachingDtos.ApproveDTO dto) {
        borrowService.approve(id, dto == null ? null : dto.getComment());
        return Result.ok();
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> reject(@PathVariable Long id, @RequestBody(required = false) TeachingDtos.ApproveDTO dto) {
        borrowService.reject(id, dto == null ? null : dto.getComment());
        return Result.ok();
    }

    @PostMapping("/conflicts")
    public Result<Map<String, Object>> conflicts(@Valid @RequestBody TeachingDtos.BorrowConflictDTO dto) {
        return Result.ok(borrowService.conflicts(dto));
    }

    @GetMapping("/usage")
    public Result<List<Map<String, Object>>> usage(@RequestParam(required = false) String from,
                                                   @RequestParam(required = false) String to,
                                                   @RequestParam(required = false) Long classroomId) {
        return Result.ok(borrowService.usage(
                from == null || from.isBlank() ? null : LocalDate.parse(from),
                to == null || to.isBlank() ? null : LocalDate.parse(to),
                classroomId));
    }

    @GetMapping("/available")
    public Result<List<Map<String, Object>>> available(@RequestParam String date,
                                                       @RequestParam Integer startSection,
                                                       @RequestParam Integer endSection,
                                                       @RequestParam(required = false) Integer people) {
        return Result.ok(borrowService.available(LocalDate.parse(date), startSection, endSection, people));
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