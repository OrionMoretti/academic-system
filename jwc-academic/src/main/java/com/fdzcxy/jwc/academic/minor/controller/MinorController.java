package com.fdzcxy.jwc.academic.minor.controller;

import com.fdzcxy.jwc.academic.minor.dto.MinorDtos;
import com.fdzcxy.jwc.academic.minor.entity.AppExtendStudy;
import com.fdzcxy.jwc.academic.minor.service.MinorApplicationService;
import com.fdzcxy.jwc.academic.minor.service.MinorCourseService;
import com.fdzcxy.jwc.academic.minor.service.MinorExtendService;
import com.fdzcxy.jwc.academic.minor.service.MinorProgramService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 模块 8：微专业与辅修接口。
 * 管理端负责项目、课程、申请审核、延长审批；学生端负责申请、选课、退选与进度。
 */
@RestController
@RequestMapping("/api/minor")
public class MinorController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final MinorProgramService programService;
    private final MinorApplicationService applicationService;
    private final MinorCourseService courseService;
    private final MinorExtendService extendService;

    public MinorController(MinorProgramService programService,
                           MinorApplicationService applicationService,
                           MinorCourseService courseService,
                           MinorExtendService extendService) {
        this.programService = programService;
        this.applicationService = applicationService;
        this.courseService = courseService;
        this.extendService = extendService;
    }

    /* ---------------- 项目管理 ---------------- */

    @GetMapping("/programs")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> programs(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String programType,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(programService.page(keyword, programType, status, pageNum, pageSize));
    }

    @GetMapping("/programs/options")
    @PreAuthorize("isAuthenticated()")
    public Result<List<Map<String, Object>>> programOptions() {
        return Result.ok(programService.options());
    }

    @GetMapping("/programs/{id}")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> programDetail(@PathVariable Long id) {
        return Result.ok(programService.detail(id));
    }

    @PostMapping("/programs")
    @PreAuthorize(ADMIN)
    public Result<Long> createProgram(@Valid @RequestBody MinorDtos.ProgramSaveDTO dto) {
        return Result.ok(programService.create(dto));
    }

    @PutMapping("/programs/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> updateProgram(@PathVariable Long id, @Valid @RequestBody MinorDtos.ProgramSaveDTO dto) {
        programService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/programs/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> deleteProgram(@PathVariable Long id) {
        programService.delete(id);
        return Result.ok();
    }

    @PostMapping("/programs/{id}/publish")
    @PreAuthorize(ADMIN)
    public Result<Void> publish(@PathVariable Long id) {
        programService.publish(id);
        return Result.ok();
    }

    @PostMapping("/programs/{id}/close")
    @PreAuthorize(ADMIN)
    public Result<Void> close(@PathVariable Long id) {
        programService.close(id);
        return Result.ok();
    }

    @GetMapping("/programs/{id}/courses")
    @PreAuthorize("isAuthenticated()")
    public Result<List<Map<String, Object>>> programCourses(@PathVariable Long id) {
        return Result.ok(programService.courses(id));
    }

    @PutMapping("/programs/{id}/courses")
    @PreAuthorize(ADMIN)
    public Result<Void> saveCourses(@PathVariable Long id, @Valid @RequestBody MinorDtos.CourseSaveDTO dto) {
        programService.saveCourses(id, dto);
        return Result.ok();
    }

    @PostMapping("/programs/{id}/validate")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> validateProgram(@PathVariable Long id) {
        return Result.ok(programService.validateBeforePublish(id));
    }

    /* ---------------- 学生申请 ---------------- */

    @GetMapping("/applications/available")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> availablePrograms() {
        return Result.ok(applicationService.availablePrograms());
    }

    @GetMapping("/applications/eligibility/{programId}")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Map<String, Object>> eligibility(@PathVariable Long programId) {
        return Result.ok(applicationService.eligibility(programId));
    }

    @PostMapping("/applications")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Long> submit(@Valid @RequestBody MinorDtos.ApplyCreateDTO dto) {
        return Result.ok(applicationService.submit(dto));
    }

    @GetMapping("/applications/my")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> myApplies() {
        return Result.ok(applicationService.myApplies());
    }

    @GetMapping("/applications/my-programs")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> myPrograms() {
        return Result.ok(applicationService.myPrograms());
    }

    @GetMapping("/applications/{id}")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> applicationDetail(@PathVariable Long id) {
        return Result.ok(applicationService.detail(id));
    }

    @PostMapping("/applications/{id}/withdraw")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Void> withdrawApplication(@PathVariable Long id) {
        applicationService.withdraw(id);
        return Result.ok();
    }

    /* ---------------- 管理端申请 ---------------- */

    @GetMapping("/applications/admin")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> adminApplies(
            @RequestParam(required = false) Long programId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(applicationService.page(programId, status, keyword, pageNum, pageSize));
    }

    @PostMapping("/applications/{id}/approve")
    @PreAuthorize(ADMIN)
    public Result<Void> approveApplication(@PathVariable Long id) {
        applicationService.approve(id);
        return Result.ok();
    }

    @PostMapping("/applications/{id}/reject")
    @PreAuthorize(ADMIN)
    public Result<Void> rejectApplication(@PathVariable Long id, @RequestBody(required = false) MinorDtos.AuditDTO dto) {
        applicationService.reject(id, dto == null ? null : dto.getComment());
        return Result.ok();
    }

    @GetMapping("/applications/stats")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> stats() {
        return Result.ok(applicationService.stats());
    }

    /* ---------------- 项目选课 ---------------- */

    @GetMapping("/courses/program")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> myProgramCourses(@RequestParam Long applyId) {
        return Result.ok(courseService.myProgramCourses(applyId));
    }

    @GetMapping("/courses/selectable")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> selectableClasses(@RequestParam Long applyId) {
        return Result.ok(courseService.selectableClasses(applyId));
    }

    @PostMapping("/courses/select")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Long> select(@Valid @RequestBody MinorDtos.SelectionCreateDTO dto) {
        return Result.ok(courseService.select(dto));
    }

    @DeleteMapping("/courses/selections/{id}")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Void> drop(@PathVariable Long id) {
        courseService.drop(id);
        return Result.ok();
    }

    @GetMapping("/courses/my-selections")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> mySelections() {
        return Result.ok(courseService.mySelections());
    }

    @GetMapping("/courses/progress")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Map<String, Object>> progress(@RequestParam Long applyId) {
        return Result.ok(courseService.progress(applyId));
    }

    /* ---------------- 延长修读 ---------------- */

    @PostMapping("/extends")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Long> applyExtend(@Valid @RequestBody MinorDtos.ExtendCreateDTO dto) {
        return Result.ok(extendService.apply(dto));
    }

    @GetMapping("/extends/my")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<List<Map<String, Object>>> myExtends() {
        return Result.ok(extendService.myExtends());
    }

    @PostMapping("/extends/{id}/withdraw")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Void> withdrawExtend(@PathVariable Long id) {
        extendService.withdraw(id);
        return Result.ok();
    }

    @GetMapping("/extends/admin")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> extendPage(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(extendService.page(status, keyword, pageNum, pageSize));
    }

    @GetMapping("/extends/{id}")
    @PreAuthorize(ADMIN)
    public Result<AppExtendStudy> extendDetail(@PathVariable Long id) {
        return Result.ok(extendService.require(id));
    }

    @PostMapping("/extends/{id}/approve")
    @PreAuthorize(ADMIN)
    public Result<Void> approveExtend(@PathVariable Long id) {
        extendService.approve(id);
        return Result.ok();
    }

    @PostMapping("/extends/{id}/reject")
    @PreAuthorize(ADMIN)
    public Result<Void> rejectExtend(@PathVariable Long id, @RequestBody(required = false) MinorDtos.AuditDTO dto) {
        extendService.reject(id, dto == null ? null : dto.getComment());
        return Result.ok();
    }
}