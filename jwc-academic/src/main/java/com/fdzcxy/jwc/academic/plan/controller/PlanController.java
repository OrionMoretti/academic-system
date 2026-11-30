package com.fdzcxy.jwc.academic.plan.controller;

import com.fdzcxy.jwc.academic.plan.service.PlanService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 模块 2 培养方案接口。写操作仅管理员/教务/秘书；查询允许登录用户。
 */
@RestController
@RequestMapping("/api/plan/programs")
@RequiredArgsConstructor
public class PlanController {

    private final PlanService planService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                         @RequestParam(defaultValue = "10") long pageSize,
                                                         @RequestParam Map<String, String> params) {
        return Result.ok(planService.page(pageNum, pageSize, params));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(planService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return Result.ok(planService.create(body));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(planService.update(id, body));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> delete(@PathVariable Long id) {
        planService.delete(id);
        return Result.ok();
    }

    @PostMapping("/{id}/copy")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> copy(@PathVariable Long id) {
        return Result.ok(planService.copy(id));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN')")
    public Result<Map<String, Object>> publish(@PathVariable Long id,
                                               @RequestBody(required = false) Map<String, Object> body) {
        Long termId = null;
        if (body != null && body.get("effectiveTermId") != null) {
            termId = ((Number) body.get("effectiveTermId")).longValue();
        }
        return Result.ok(planService.publish(id, termId));
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN')")
    public Result<Map<String, Object>> archive(@PathVariable Long id) {
        return Result.ok(planService.archive(id));
    }

    @GetMapping("/{id}/courses")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<List<Map<String, Object>>> courses(@PathVariable Long id) {
        return Result.ok(planService.courses(id));
    }

    @PostMapping("/{id}/courses")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> addCourse(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return Result.ok(planService.addCourse(id, body));
    }

    @PutMapping("/{id}/courses/{programCourseId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> updateCourse(@PathVariable Long id, @PathVariable Long programCourseId,
                                     @RequestBody Map<String, Object> body) {
        planService.updateCourse(id, programCourseId, body);
        return Result.ok();
    }

    @DeleteMapping("/{id}/courses/{programCourseId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> deleteCourse(@PathVariable Long id, @PathVariable Long programCourseId) {
        planService.deleteCourse(id, programCourseId);
        return Result.ok();
    }

    @GetMapping("/{id}/requirements")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<List<Map<String, Object>>> requirements(@PathVariable Long id) {
        return Result.ok(planService.requirements(id));
    }

    @PutMapping("/{id}/requirements")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> replaceRequirements(@PathVariable Long id,
                                                           @RequestBody Object body) {
        return Result.ok(planService.replaceRequirements(id, items(body)));
    }

    @GetMapping("/{id}/substitutions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<List<Map<String, Object>>> substitutions(@PathVariable Long id) {
        return Result.ok(planService.substitutions(id));
    }

    @PutMapping("/{id}/substitutions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> replaceSubstitutions(@PathVariable Long id,
                                                            @RequestBody Object body) {
        return Result.ok(planService.replaceSubstitutions(id, items(body)));
    }

    @GetMapping("/{id}/prerequisites")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<List<Map<String, Object>>> prerequisites(@PathVariable Long id) {
        return Result.ok(planService.prerequisites(id));
    }

    @PostMapping("/{id}/prerequisites")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> addPrerequisite(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        planService.addPrerequisite(id, body);
        return Result.ok();
    }

    @DeleteMapping("/{id}/prerequisites/{prerequisiteId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> deletePrerequisite(@PathVariable Long id, @PathVariable Long prerequisiteId) {
        planService.deletePrerequisite(id, prerequisiteId);
        return Result.ok();
    }

    @PostMapping("/{id}/validate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> validate(@PathVariable Long id) {
        return Result.ok(planService.validate(id));
    }

    @GetMapping("/effective")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> effective(@RequestParam Long majorId,
                                                 @RequestParam(required = false) Long directionId,
                                                 @RequestParam Integer gradeYear,
                                                 @RequestParam(defaultValue = "FULL_TIME") String studyForm) {
        return Result.ok(planService.effective(majorId, directionId, gradeYear, studyForm));
    }

    @GetMapping("/versions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<List<Map<String, Object>>> versions(@RequestParam Long majorId,
                                                      @RequestParam Integer gradeYear) {
        return Result.ok(planService.versions(majorId, gradeYear));
    }

    @GetMapping("/{id}/export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        byte[] csv = planService.exportCsv(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=program-" + id + ".csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> items(Object body) {
        if (body instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        if (body instanceof Map<?, ?> map && map.get("items") instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        return List.of();
    }
}