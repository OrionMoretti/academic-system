package com.fdzcxy.jwc.academic.exam.controller;

import com.fdzcxy.jwc.academic.exam.dto.ExamDtos;
import com.fdzcxy.jwc.academic.exam.service.UnifiedScoreService;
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
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 统考成绩（计算机等级、英语等级等）接口。
 */
@RestController
@RequestMapping("/api/exams/unified-scores")
@RequiredArgsConstructor
public class UnifiedScoreController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final UnifiedScoreService unifiedScoreService;
    private final ExamSupport support;

    @GetMapping
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(required = false) String examType,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) Long studentId,
                                                        @RequestParam(defaultValue = "1") long pageNum,
                                                        @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(unifiedScoreService.page(examType, keyword, studentId, pageNum, pageSize));
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('STUDENT','SUPER_ADMIN','ADMIN')")
    public Result<List<Map<String, Object>>> my() {
        return Result.ok(unifiedScoreService.myScores(support.studentId()));
    }

    @GetMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(unifiedScoreService.detail(id));
    }

    @PostMapping
    @PreAuthorize(ADMIN)
    public Result<Long> create(@Valid @RequestBody ExamDtos.UnifiedScoreSaveDTO dto) {
        dto.setId(null);
        return Result.ok(unifiedScoreService.save(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Long> update(@PathVariable Long id, @Valid @RequestBody ExamDtos.UnifiedScoreSaveDTO dto) {
        dto.setId(id);
        return Result.ok(unifiedScoreService.save(dto));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> remove(@PathVariable Long id) {
        unifiedScoreService.remove(id);
        return Result.ok();
    }

    @PostMapping("/import")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> importCsv(@RequestParam("file") MultipartFile file) {
        return Result.ok(unifiedScoreService.importCsv(file));
    }

    @GetMapping("/export")
    @PreAuthorize(ADMIN)
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String examType) {
        byte[] bytes = unifiedScoreService.exportCsv(examType).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=unified-scores.csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(bytes);
    }
}