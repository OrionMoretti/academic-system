package com.fdzcxy.jwc.academic.teaching.controller;

import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.service.ScheduleService;
import com.fdzcxy.jwc.academic.teaching.service.TeachingClassService;
import com.fdzcxy.jwc.academic.teaching.support.TeachingSupport;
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
 * 模块 3 教学班接口。管理端维护；教师端通过 /my 查询本人教学班和课表。
 */
@RestController
@RequestMapping("/api/teaching/classes")
@RequiredArgsConstructor
public class ClassController {

    private final TeachingClassService classService;
    private final ScheduleService scheduleService;
    private final JdbcTemplate jdbc;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize,
                                                        @RequestParam(required = false) Long termId,
                                                        @RequestParam(required = false) Long deptId,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) Long courseId,
                                                        @RequestParam(required = false) Long teacherId) {
        return Result.ok(classService.page(termId, deptId, status, keyword, courseId, teacherId, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER')")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(classService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Long> create(@Valid @RequestBody TeachingDtos.ClassSaveDTO dto) {
        return Result.ok(classService.create(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody TeachingDtos.ClassSaveDTO dto) {
        classService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> delete(@PathVariable Long id) {
        classService.delete(id);
        return Result.ok();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> status(@PathVariable Long id, @Valid @RequestBody TeachingDtos.ClassStatusDTO dto) {
        classService.changeStatus(id, dto.getStatus());
        return Result.ok();
    }

    @GetMapping("/{id}/teachers")
    public Result<List<Map<String, Object>>> teachers(@PathVariable Long id) {
        return Result.ok(classService.teachers(id));
    }

    @PutMapping("/{id}/teachers")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> teachers(@PathVariable Long id, @Valid @RequestBody TeachingDtos.TeacherAssignDTO dto) {
        classService.assignTeachers(id, dto.getTeachers());
        return Result.ok();
    }

    @GetMapping("/{id}/scopes")
    public Result<List<Map<String, Object>>> scopes(@PathVariable Long id) {
        return Result.ok(classService.scopes(id));
    }

    @PutMapping("/{id}/scopes")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> scopes(@PathVariable Long id, @Valid @RequestBody TeachingDtos.ScopeAssignDTO dto) {
        classService.assignScopes(id, dto.getScopes());
        return Result.ok();
    }

    @GetMapping("/{id}/students")
    public Result<List<Map<String, Object>>> students(@PathVariable Long id) {
        return Result.ok(classService.students(id));
    }

    @GetMapping("/{id}/textbooks")
    public Result<List<Map<String, Object>>> textbooks(@PathVariable Long id) {
        return Result.ok(classService.textbooks(id));
    }

    @PutMapping("/{id}/textbooks")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> textbooks(@PathVariable Long id, @Valid @RequestBody TeachingDtos.TextbookAssignDTO dto) {
        classService.assignTextbooks(id, dto.getTextbooks());
        return Result.ok();
    }

    @PostMapping("/batch")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Integer> batch(@Valid @RequestBody TeachingDtos.ClassBatchDTO dto) {
        return Result.ok(classService.batch(dto.getClasses()));
    }

    @PostMapping("/{id}/copy")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Long> copy(@PathVariable Long id) {
        return Result.ok(classService.copy(id));
    }

    @GetMapping("/options")
    public Result<List<Map<String, Object>>> options(@RequestParam(required = false) Long termId) {
        return Result.ok(classService.options(termId));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('TEACHER')")
    public Result<Map<String, Object>> my(@RequestParam(required = false) Long termId) {
        Long teacherId = teacherId();
        List<Map<String, Object>> classes = classService.myClasses(teacherId, termId);
        return Result.ok(Map.of("classes", classes,
                "schedules", scheduleService.teacherSchedules(teacherId, termId)));
    }

    private Long teacherId() {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM base_teacher WHERE deleted=0 AND user_id=?", Long.class, SecurityUtils.getUserId());
        if (ids.isEmpty()) {
            throw new com.fdzcxy.jwc.common.exception.BizException(com.fdzcxy.jwc.common.api.ErrorCode.TEACHER_NOT_FOUND);
        }
        return ids.get(0);
    }
}