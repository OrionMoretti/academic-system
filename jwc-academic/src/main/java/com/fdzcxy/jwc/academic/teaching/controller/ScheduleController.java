package com.fdzcxy.jwc.academic.teaching.controller;

import com.fdzcxy.jwc.academic.teaching.dto.TeachingDtos;
import com.fdzcxy.jwc.academic.teaching.service.ScheduleService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 模块 3 排课接口：手工/批量/自动排课、发布、冲突检测、课表与导出。
 */
@RestController
@RequestMapping("/api/teaching/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;
    private final JdbcTemplate jdbc;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER')")
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize,
                                                        @RequestParam(required = false) Long termId,
                                                        @RequestParam(required = false) Long classId,
                                                        @RequestParam(required = false) Long teacherId,
                                                        @RequestParam(required = false) Long classroomId,
                                                        @RequestParam(required = false) Long timeSlotId,
                                                        @RequestParam(required = false) String publishStatus) {
        return Result.ok(scheduleService.page(termId, classId, teacherId, classroomId, timeSlotId,
                publishStatus, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(scheduleService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Long> create(@Valid @RequestBody TeachingDtos.ScheduleSaveDTO dto) {
        return Result.ok(scheduleService.create(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody TeachingDtos.ScheduleSaveDTO dto) {
        scheduleService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Void> delete(@PathVariable Long id) {
        scheduleService.delete(id);
        return Result.ok();
    }

    @PostMapping("/batch")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Integer> batch(@Valid @RequestBody TeachingDtos.ScheduleBatchDTO dto) {
        return Result.ok(scheduleService.batch(dto.getSchedules()));
    }

    @PostMapping("/conflicts")
    public Result<Map<String, Object>> conflicts(@RequestBody TeachingDtos.ConflictQueryDTO dto) {
        return Result.ok(scheduleService.conflicts(dto));
    }

    @PostMapping("/auto")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Map<String, Object>> auto(@Valid @RequestBody TeachingDtos.AutoRequestDTO dto) {
        return Result.ok(scheduleService.auto(dto));
    }

    @PostMapping("/auto-commit")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public Result<Integer> autoCommit(@Valid @RequestBody TeachingDtos.AutoCommitDTO dto) {
        return Result.ok(scheduleService.autoCommit(dto));
    }

    @PostMapping("/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN')")
    public Result<Integer> publish(@Valid @RequestBody TeachingDtos.PublishDTO dto) {
        return Result.ok(scheduleService.publish(dto));
    }

    @PostMapping("/unpublish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN')")
    public Result<Integer> unpublish(@Valid @RequestBody TeachingDtos.UnpublishDTO dto) {
        return Result.ok(scheduleService.unpublish(dto.getTermId()));
    }

    @GetMapping("/publish-status")
    public Result<Map<String, Object>> publishStatus(@RequestParam Long termId) {
        return Result.ok(scheduleService.publishStatus(termId));
    }

    @GetMapping("/teacher/{teacherId}")
    public Result<List<Map<String, Object>>> teacher(@PathVariable Long teacherId,
                                                     @RequestParam(required = false) Long termId) {
        return Result.ok(scheduleService.teacherSchedules(teacherId, termId));
    }

    @GetMapping("/classroom/{classroomId}")
    public Result<List<Map<String, Object>>> classroom(@PathVariable Long classroomId,
                                                       @RequestParam(required = false) Long termId) {
        return Result.ok(scheduleService.classroomSchedules(classroomId, termId));
    }

    @GetMapping("/weeks")
    public Result<Map<String, Object>> weeks(@RequestParam(required = false) Long termId) {
        Long studentId = null;
        Long teacherId = null;
        String userType = SecurityUtils.getLoginUser().getUserType();
        if ("STUDENT".equals(userType)) {
            List<Long> ids = jdbc.queryForList("SELECT id FROM base_student WHERE deleted=0 AND user_id=?",
                    Long.class, SecurityUtils.getUserId());
            studentId = ids.isEmpty() ? null : ids.get(0);
        } else if ("TEACHER".equals(userType)) {
            List<Long> ids = jdbc.queryForList("SELECT id FROM base_teacher WHERE deleted=0 AND user_id=?",
                    Long.class, SecurityUtils.getUserId());
            teacherId = ids.isEmpty() ? null : ids.get(0);
        }
        return Result.ok(scheduleService.weeks(termId, teacherId, studentId));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('TEACHER')")
    public Result<Map<String, Object>> my(@RequestParam(required = false) Long termId) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM base_teacher WHERE deleted=0 AND user_id=?",
                Long.class, SecurityUtils.getUserId());
        if (ids.isEmpty()) {
            throw new com.fdzcxy.jwc.common.exception.BizException(com.fdzcxy.jwc.common.api.ErrorCode.TEACHER_NOT_FOUND);
        }
        return Result.ok(scheduleService.weeks(termId, ids.get(0), null));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY')")
    public ResponseEntity<byte[]> export(@RequestParam Long termId) {
        List<Map<String, Object>> rows = scheduleService.export(termId);
        StringBuilder csv = new StringBuilder("教学班号,教学班,课程,教师,教室,时间片,起始周,结束周,周模式\n");
        for (Map<String, Object> row : rows) {
            csv.append(csv(row.get("classCode"))).append(',')
                    .append(csv(row.get("className"))).append(',')
                    .append(csv(row.get("courseName"))).append(',')
                    .append(csv(row.get("teacherName"))).append(',')
                    .append(csv(row.get("roomName"))).append(',')
                    .append(csv(row.get("slotCode"))).append(',')
                    .append(csv(row.get("weekStart"))).append(',')
                    .append(csv(row.get("weekEnd"))).append(',')
                    .append(csv(row.get("weekPattern"))).append('\n');
        }
        byte[] bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=schedules.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(bytes);
    }

    private String csv(Object value) {
        String s = value == null ? "" : value.toString();
        return '"' + s.replace("\"", "\"\"") + '"';
    }
}