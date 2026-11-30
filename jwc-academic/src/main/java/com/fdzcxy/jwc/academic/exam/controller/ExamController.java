package com.fdzcxy.jwc.academic.exam.controller;

import com.fdzcxy.jwc.academic.exam.dto.ExamDtos;
import com.fdzcxy.jwc.academic.exam.service.ExamService;
import com.fdzcxy.jwc.academic.exam.support.ExamSupport;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 考试安排接口。
 */
@RestController
@RequestMapping("/api/exams")
@RequiredArgsConstructor
public class ExamController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final ExamService examService;
    private final ExamSupport support;

    @GetMapping
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(required = false) Long termId,
                                                        @RequestParam(required = false) String examType,
                                                        @RequestParam(required = false) String status,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(examService.page(termId, examType, status, keyword, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(examService.detail(id));
    }

    @PostMapping
    @PreAuthorize(ADMIN)
    public Result<Long> create(@Valid @RequestBody ExamDtos.ExamSaveDTO dto) {
        dto.setId(null);
        return Result.ok(examService.save(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Long> update(@PathVariable Long id, @Valid @RequestBody ExamDtos.ExamSaveDTO dto) {
        dto.setId(id);
        return Result.ok(examService.save(dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> remove(@PathVariable Long id) {
        examService.remove(id);
        return Result.ok();
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize(ADMIN)
    public Result<Void> publish(@PathVariable Long id) {
        examService.publish(id);
        return Result.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize(ADMIN)
    public Result<Void> cancel(@PathVariable Long id) {
        examService.cancel(id);
        return Result.ok();
    }

    @GetMapping("/{id}/rooms")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> rooms(@PathVariable Long id) {
        return Result.ok(examService.rooms(id));
    }

    @PutMapping("/{id}/rooms")
    @PreAuthorize(ADMIN)
    public Result<Void> saveRooms(@PathVariable Long id, @Valid @RequestBody ExamDtos.RoomListDTO dto) {
        examService.saveRooms(id, dto.getRooms());
        return Result.ok();
    }

    @GetMapping("/{id}/invigilators")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> invigilators(@PathVariable Long id) {
        return Result.ok(examService.invigilators(id));
    }

    @PutMapping("/{id}/invigilators")
    @PreAuthorize(ADMIN)
    public Result<Void> saveInvigilators(@PathVariable Long id,
                                         @Valid @RequestBody ExamDtos.InvigilatorListDTO dto) {
        examService.saveInvigilators(id, dto.getInvigilators());
        return Result.ok();
    }

    @PostMapping("/{id}/students/sync")
    @PreAuthorize(ADMIN)
    public Result<Integer> syncStudents(@PathVariable Long id) {
        return Result.ok(examService.syncStudents(id));
    }

    @GetMapping("/{id}/students")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> students(@PathVariable Long id,
                                                            @RequestParam(required = false) Long roomId,
                                                            @RequestParam(required = false) String keyword,
                                                            @RequestParam(defaultValue = "1") long pageNum,
                                                            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(examService.students(id, roomId, keyword, pageNum, pageSize));
    }

    @PostMapping("/{id}/seating")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> seating(@PathVariable Long id,
                                               @RequestBody(required = false) ExamDtos.SeatingDTO dto) {
        return Result.ok(examService.seating(id, dto == null ? new ExamDtos.SeatingDTO() : dto));
    }

    @PostMapping("/conflicts")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> conflicts(@Valid @RequestBody ExamDtos.ConflictQueryDTO dto) {
        return Result.ok(examService.detect(dto));
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('STUDENT','SUPER_ADMIN','ADMIN')")
    public Result<List<Map<String, Object>>> my() {
        return Result.ok(examService.myExams(support.studentId()));
    }

    @GetMapping("/my-invigilation")
    @PreAuthorize("hasAnyRole('TEACHER','SUPER_ADMIN','ADMIN')")
    public Result<List<Map<String, Object>>> myInvigilation() {
        return Result.ok(examService.myInvigilation(support.teacherId()));
    }

    @GetMapping("/statistics")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> statistics(@RequestParam(required = false) Long termId) {
        return Result.ok(examService.statistics(termId));
    }

    @GetMapping("/options/classes")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> classOptions() {
        return Result.ok(examService.classOptions());
    }

    @GetMapping("/options/classrooms")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> classroomOptions() {
        return Result.ok(examService.classroomOptions());
    }

    @GetMapping("/options/teachers")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> teacherOptions() {
        return Result.ok(examService.teacherOptions());
    }

    @GetMapping("/export")
    @PreAuthorize(ADMIN)
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Long termId) {
        Long t = termId == null ? support.currentTermId() : termId;
        byte[] bytes = examService.exportCsv(t).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=exams.csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(bytes);
    }
}