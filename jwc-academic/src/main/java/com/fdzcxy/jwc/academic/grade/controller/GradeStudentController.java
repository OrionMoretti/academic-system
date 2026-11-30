package com.fdzcxy.jwc.academic.grade.controller;

import com.fdzcxy.jwc.academic.grade.service.GradeQueryService;
import com.fdzcxy.jwc.academic.grade.service.GradeSettlementService;
import com.fdzcxy.jwc.academic.grade.service.TranscriptPdfService;
import com.fdzcxy.jwc.academic.grade.support.GradeSupport;
import com.fdzcxy.jwc.common.api.Result;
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
 * 学生成绩查询：我的成绩、成绩单、PDF、GPA、成绩统计。
 */
@RestController
@RequestMapping("/api/grades")
@RequiredArgsConstructor
public class GradeStudentController {

    private static final String STUDENT = "hasRole('STUDENT')";
    private static final String STAFF = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER','ADMIN','ACADEMIC','SECRETARY')";
    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final GradeQueryService queryService;
    private final GradeSettlementService settlementService;
    private final TranscriptPdfService pdfService;
    private final GradeSupport support;

    @GetMapping("/my")
    @PreAuthorize(STUDENT)
    public Result<List<Map<String, Object>>> myGrades(@RequestParam(required = false) Long termId,
                                                      @RequestParam(required = false) String courseType) {
        return Result.ok(queryService.myGrades(support.studentId(), termId, courseType));
    }

    @GetMapping("/my-gpa")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> myGpa() {
        return Result.ok(settlementService.myGpa(support.studentId()));
    }

    @GetMapping("/my-transcript")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> transcript() {
        return Result.ok(queryService.transcript(support.studentId()));
    }

    @GetMapping("/transcript/pdf")
    @PreAuthorize(STUDENT)
    public ResponseEntity<byte[]> transcriptPdf() {
        Long studentId = support.studentId();
        byte[] bytes = pdfService.transcript(studentId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=transcript.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @GetMapping("/my-components")
    @PreAuthorize(STUDENT)
    public Result<List<Map<String, Object>>> components() {
        return Result.ok(queryService.componentScores(support.studentId()));
    }

    @GetMapping("/statistics")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> statistics(@RequestParam(required = false) Long termId,
                                                  @RequestParam(required = false) Long classId,
                                                  @RequestParam(required = false) Long courseId) {
        return Result.ok(queryService.statistics(termId, classId, courseId));
    }

    @GetMapping("/gpa-distribution")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> gpaDistribution(@RequestParam(required = false) Long termId) {
        return Result.ok(queryService.gpaDistribution(termId));
    }

    @GetMapping("/export")
    @PreAuthorize(STAFF)
    public ResponseEntity<byte[]> export(@RequestParam(required = false) Long termId,
                                         @RequestParam(required = false) Long classId,
                                         @RequestParam(required = false) Long courseId) {
        List<Map<String, Object>> rows = queryService.export(termId, classId, courseId);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("学号,姓名,课程,总评,等级,绩点,是否及格,成绩性质\n");
        for (Map<String, Object> row : rows) {
            sb.append(csv(row.get("studentNo"))).append(',')
                    .append(csv(row.get("studentName"))).append(',')
                    .append(csv(row.get("courseName"))).append(',')
                    .append(csv(row.get("totalScore"))).append(',')
                    .append(csv(row.get("levelResult"))).append(',')
                    .append(csv(row.get("gradePoint"))).append(',')
                    .append(csv(row.get("isPass"))).append(',')
                    .append(csv(row.get("recordType"))).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=grades.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String csv(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value).replace("\"", "\"\"");
        return text.contains(",") || text.contains("\"") || text.contains("\n")
                ? "\"" + text + "\"" : text;
    }
}