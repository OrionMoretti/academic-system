package com.fdzcxy.jwc.academic.grade.controller;

import com.fdzcxy.jwc.academic.grade.dto.GradeDtos;
import com.fdzcxy.jwc.academic.grade.service.EvalService;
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
 * 课程评教：教务建任务、学生评教、教师查看聚合结果。
 */
@RestController
@RequestMapping("/api/eval")
@RequiredArgsConstructor
public class EvalController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";
    private static final String TEACHER_OR_ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','TEACHER','ADMIN','ACADEMIC','SECRETARY')";
    private static final String STUDENT = "hasRole('STUDENT')";

    private final EvalService evalService;

    @GetMapping("/tasks")
    @PreAuthorize(TEACHER_OR_ADMIN)
    public Result<PageResult<Map<String, Object>>> tasks(@RequestParam(required = false) String status,
                                                         @RequestParam(required = false) Long termId,
                                                         @RequestParam(defaultValue = "1") long pageNum,
                                                         @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(evalService.tasks(status, termId, pageNum, pageSize));
    }

    @PostMapping("/tasks")
    @PreAuthorize(ADMIN)
    public Result<Long> create(@RequestBody @Valid GradeDtos.EvalTaskSaveDTO dto) {
        return Result.ok(evalService.create(dto));
    }

    @PutMapping("/tasks/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid GradeDtos.EvalTaskSaveDTO dto) {
        evalService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/tasks/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        evalService.delete(id);
        return Result.ok();
    }

    @PostMapping("/tasks/{id}/publish")
    @PreAuthorize(ADMIN)
    public Result<Void> publish(@PathVariable Long id) {
        evalService.publish(id);
        return Result.ok();
    }

    @PostMapping("/tasks/{id}/close")
    @PreAuthorize(ADMIN)
    public Result<Void> close(@PathVariable Long id) {
        evalService.close(id);
        return Result.ok();
    }

    @GetMapping("/tasks/{id}/classes")
    @PreAuthorize(TEACHER_OR_ADMIN)
    public Result<List<Map<String, Object>>> classes(@PathVariable Long id) {
        return Result.ok(evalService.classes(id));
    }

    @PutMapping("/tasks/{id}/classes")
    @PreAuthorize(ADMIN)
    public Result<Void> saveClasses(@PathVariable Long id,
                                    @RequestBody GradeDtos.EvalClassSaveDTO dto) {
        evalService.saveClasses(id, dto);
        return Result.ok();
    }

    @GetMapping("/tasks/{id}/questions")
    @PreAuthorize(TEACHER_OR_ADMIN)
    public Result<List<Map<String, Object>>> questions(@PathVariable Long id) {
        return Result.ok(evalService.questions(id));
    }

    @PutMapping("/tasks/{id}/questions")
    @PreAuthorize(ADMIN)
    public Result<Void> saveQuestions(@PathVariable Long id,
                                      @RequestBody GradeDtos.EvalQuestionSaveDTO dto) {
        evalService.saveQuestions(id, dto);
        return Result.ok();
    }

    @GetMapping("/my-tasks")
    @PreAuthorize(STUDENT)
    public Result<List<Map<String, Object>>> myTasks() {
        return Result.ok(evalService.myTasks());
    }

    @GetMapping("/tasks/{taskClassId}/form")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> form(@PathVariable Long taskClassId) {
        return Result.ok(evalService.form(taskClassId));
    }

    @PostMapping("/tasks/{taskClassId}/submit")
    @PreAuthorize(STUDENT)
    public Result<Void> submit(@PathVariable Long taskClassId,
                               @RequestBody GradeDtos.EvalSubmitDTO dto) {
        evalService.submit(taskClassId, dto);
        return Result.ok();
    }

    @GetMapping("/results")
    @PreAuthorize(TEACHER_OR_ADMIN)
    public Result<Map<String, Object>> results(@RequestParam(required = false) Long taskId,
                                               @RequestParam(required = false) Long classId) {
        return Result.ok(evalService.results(taskId, classId));
    }

    @GetMapping("/teaching-award")
    @PreAuthorize(TEACHER_OR_ADMIN)
    public Result<List<Map<String, Object>>> award(@RequestParam Long taskId) {
        return Result.ok(evalService.teachingAward(taskId));
    }

    @GetMapping("/export")
    @PreAuthorize(TEACHER_OR_ADMIN)
    public ResponseEntity<byte[]> export(@RequestParam Long taskId) {
        List<Map<String, Object>> rows = evalService.exportResults(taskId);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("教学班,课程,教师,参评人数,平均分\n");
        for (Map<String, Object> row : rows) {
            sb.append(csv(row.get("classCode"))).append(',')
                    .append(csv(row.get("courseName"))).append(',')
                    .append(csv(row.get("teacherName"))).append(',')
                    .append(csv(row.get("recordCount"))).append(',')
                    .append(csv(row.get("avgScore"))).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=eval-result.csv")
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