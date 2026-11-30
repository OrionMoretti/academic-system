package com.fdzcxy.jwc.academic.basedata.controller;

import com.fdzcxy.jwc.academic.basedata.service.BaseDataService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 模块 2 基础数据接口。
 *
 * <p>URL 统一为 /api/base/{resource}，resource 由服务端白名单校验；
 * 不把表名直接拼进 SQL，避免注入和越权。</p>
 */
@RestController
@RequestMapping("/api/base")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
public class BaseDataController {

    private final BaseDataService baseDataService;

    @GetMapping("/{resource}")
    public Result<PageResult<Map<String, Object>>> page(@PathVariable String resource,
                                                        @RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize,
                                                        @RequestParam Map<String, String> params) {
        return Result.ok(baseDataService.page(resource, pageNum, pageSize, params));
    }

    @GetMapping("/{resource}/{id}")
    public Result<Map<String, Object>> get(@PathVariable String resource, @PathVariable Long id) {
        return Result.ok(baseDataService.get(resource, id));
    }

    @PostMapping("/{resource}")
    public Result<Map<String, Object>> create(@PathVariable String resource,
                                              @RequestBody Map<String, Object> body) {
        return Result.ok(baseDataService.create(resource, body));
    }

    @PutMapping("/{resource}/{id}")
    public Result<Map<String, Object>> update(@PathVariable String resource, @PathVariable Long id,
                                              @RequestBody Map<String, Object> body) {
        return Result.ok(baseDataService.update(resource, id, body));
    }

    @DeleteMapping("/{resource}/{id}")
    public Result<Void> delete(@PathVariable String resource, @PathVariable Long id) {
        baseDataService.delete(resource, id);
        return Result.ok();
    }

    /** 树形数据：院系、课程类别。 */
    @GetMapping("/{resource}/tree")
    public Result<List<Map<String, Object>>> tree(@PathVariable String resource) {
        return Result.ok(baseDataService.tree(resource));
    }

    /** 学生/教师只读选项接口，登录即可访问。 */
    @GetMapping("/options/{type}")
    @PreAuthorize("isAuthenticated()")
    public Result<List<Map<String, Object>>> options(@PathVariable String type) {
        return Result.ok(baseDataService.options(type));
    }

    @GetMapping("/terms/current")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> currentTerm() {
        return Result.ok(baseDataService.currentTerm());
    }

    @PutMapping("/terms/{id}/current")
    public Result<Void> setCurrentTerm(@PathVariable Long id) {
        baseDataService.setCurrentTerm(id);
        return Result.ok();
    }

    @PostMapping("/calendars/generate")
    public Result<Map<String, Object>> generateCalendar(@RequestBody Map<String, Object> body) {
        Object termId = body.get("termId");
        if (termId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "termId 不能为空");
        }
        return Result.ok(baseDataService.generateCalendar(((Number) termId).longValue()));
    }

    @PutMapping("/calendars/{date}")
    public Result<Void> updateCalendar(@PathVariable String date, @RequestBody Map<String, Object> body) {
        Object termId = body.get("termId");
        Object dayType = body.get("dayType");
        if (termId == null || dayType == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "termId、dayType 不能为空");
        }
        baseDataService.updateCalendar(((Number) termId).longValue(), LocalDate.parse(date),
                dayType.toString(), body.get("remark") == null ? null : body.get("remark").toString());
        return Result.ok();
    }

    /** 课程先修关系快捷查询，等价于 /course-prerequisites?courseId=。 */
    @GetMapping("/courses/{id}/prerequisites")
    public Result<PageResult<Map<String, Object>>> coursePrerequisites(@PathVariable Long id) {
        return Result.ok(baseDataService.page("course-prerequisites", 1, 100, Map.of("courseId", id.toString())));
    }

    @GetMapping("/courses/{id}/links")
    public Result<PageResult<Map<String, Object>>> courseLinks(@PathVariable Long id) {
        return Result.ok(baseDataService.page("course-links", 1, 100, Map.of("courseId", id.toString())));
    }

    @GetMapping("/teachers/{id}/courses")
    public Result<PageResult<Map<String, Object>>> teacherCourses(@PathVariable Long id) {
        return Result.ok(baseDataService.page("teacher-courses", 1, 100, Map.of("teacherId", id.toString())));
    }
}