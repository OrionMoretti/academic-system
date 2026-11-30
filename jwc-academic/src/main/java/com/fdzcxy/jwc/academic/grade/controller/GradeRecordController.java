package com.fdzcxy.jwc.academic.grade.controller;

import com.fdzcxy.jwc.academic.grade.dto.GradeDtos;
import com.fdzcxy.jwc.academic.grade.service.GradeConfigService;
import com.fdzcxy.jwc.academic.grade.service.GradeRecordService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 成绩录入：考核方案、分项成绩、总评计算、整班提交、成绩台账。
 */
@RestController
@RequestMapping("/api/grades")
@RequiredArgsConstructor
public class GradeRecordController {

    private static final String STAFF = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER','ADMIN','ACADEMIC','SECRETARY')";

    private final GradeRecordService recordService;
    private final GradeConfigService configService;

    @GetMapping("/classes")
    @PreAuthorize(STAFF)
    public Result<List<Map<String, Object>>> classes(@RequestParam(required = false) Long termId) {
        return Result.ok(recordService.classes(termId));
    }

    @GetMapping("/classes/{classId}/students")
    @PreAuthorize(STAFF)
    public Result<Map<String, Object>> students(@PathVariable Long classId) {
        return Result.ok(recordService.students(classId));
    }

    @GetMapping("/classes/{classId}/components")
    @PreAuthorize(STAFF)
    public Result<List<Map<String, Object>>> components(@PathVariable Long classId) {
        return Result.ok(recordService.components(classId));
    }

    @GetMapping("/assess-config")
    @PreAuthorize(STAFF)
    public Result<Map<String, Object>> config(@RequestParam Long classId) {
        return Result.ok(configService.get(classId));
    }

    @PutMapping("/assess-config")
    @PreAuthorize(STAFF)
    public Result<Void> saveConfig(@RequestBody @Valid GradeDtos.AssessConfigSaveDTO dto) {
        configService.save(dto);
        return Result.ok();
    }

    @PostMapping("/classes/{classId}/components")
    @PreAuthorize(STAFF)
    public Result<Integer> saveComponents(@PathVariable Long classId,
                                          @RequestBody @Valid GradeDtos.ComponentSaveDTO dto) {
        dto.setClassId(classId);
        return Result.ok(recordService.saveComponents(dto));
    }

    @PostMapping("/classes/{classId}/calculate")
    @PreAuthorize(STAFF)
    public Result<Map<String, Object>> calculate(@PathVariable Long classId) {
        return Result.ok(recordService.calculate(classId));
    }

    @PostMapping("/classes/{classId}/submit")
    @PreAuthorize(STAFF)
    public Result<Long> submit(@PathVariable Long classId) {
        return Result.ok(recordService.submitClass(classId));
    }

    @GetMapping("/grade-records")
    @PreAuthorize(STAFF)
    public Result<PageResult<Map<String, Object>>> records(@RequestParam(required = false) Long termId,
                                                           @RequestParam(required = false) Long classId,
                                                           @RequestParam(required = false) Long courseId,
                                                           @RequestParam(required = false) String status,
                                                           @RequestParam(defaultValue = "1") long pageNum,
                                                           @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(recordService.records(termId, classId, courseId, status, pageNum, pageSize));
    }

    @GetMapping("/grade-records/{id}")
    @PreAuthorize(STAFF)
    public Result<Map<String, Object>> record(@PathVariable Long id) {
        return Result.ok(recordService.detail(id));
    }

    @PutMapping("/grade-records/{id}")
    @PreAuthorize(STAFF)
    public Result<Void> updateRecord(@PathVariable Long id,
                                     @RequestBody @Valid GradeDtos.RecordUpdateDTO dto) {
        recordService.updateRecord(id, dto);
        return Result.ok();
    }

    @PostMapping("/grade-records/{id}/exam-status")
    @PreAuthorize(STAFF)
    public Result<Void> examStatus(@PathVariable Long id,
                                   @RequestBody @Valid GradeDtos.ExamStatusDTO dto) {
        recordService.updateExamStatus(id, dto);
        return Result.ok();
    }

    @GetMapping("/options")
    @PreAuthorize(STAFF)
    public Result<Map<String, Object>> options(@RequestParam(required = false) Long termId) {
        return Result.ok(recordService.options(termId));
    }
}