package com.fdzcxy.jwc.academic.enrollment.controller;

import com.fdzcxy.jwc.academic.enrollment.dto.EnrollmentDtos;
import com.fdzcxy.jwc.academic.enrollment.service.EnrollmentService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 模块 4 选课管理接口：轮次、开放教学班、选课、退选、抽签、课表。
 *
 * <p>学生身份由 JWT 与 EnrollmentSupport 内部解析，前端不传 studentId。</p>
 */
@RestController
@RequestMapping("/api/enrollment")
@RequiredArgsConstructor
public class EnrollmentController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";
    private static final String STUDENT = "hasRole('STUDENT')";

    private final EnrollmentService service;

    // ==================== 轮次 ====================

    @GetMapping("/rounds")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> rounds(
            @RequestParam(required = false) Long termId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String mode,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(service.pageRounds(termId, status, mode, keyword, pageNum, pageSize));
    }

    @GetMapping("/rounds/active")
    @PreAuthorize("isAuthenticated()")
    public Result<List<Map<String, Object>>> activeRounds() {
        return Result.ok(service.activeRounds());
    }

    @GetMapping("/rounds/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> round(@PathVariable Long id) {
        return Result.ok(service.roundDetail(id));
    }

    @PostMapping("/rounds")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> createRound(@Valid @RequestBody EnrollmentDtos.RoundSaveDTO dto) {
        return Result.ok(service.createRound(dto));
    }

    @PutMapping("/rounds/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> updateRound(@PathVariable Long id,
                                                   @Valid @RequestBody EnrollmentDtos.RoundSaveDTO dto) {
        return Result.ok(service.updateRound(id, dto));
    }

    @DeleteMapping("/rounds/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> deleteRound(@PathVariable Long id) {
        service.deleteRound(id);
        return Result.ok();
    }

    @PostMapping("/rounds/{id}/publish")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> publishRound(@PathVariable Long id) {
        return Result.ok(service.publishRound(id));
    }

    @PostMapping("/rounds/{id}/close")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> closeRound(@PathVariable Long id) {
        return Result.ok(service.closeRound(id));
    }

    @GetMapping("/rounds/{id}/scopes")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> scopes(@PathVariable Long id) {
        return Result.ok(service.scopes(id));
    }

    @PutMapping("/rounds/{id}/scopes")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> saveScopes(@PathVariable Long id,
                                                        @RequestBody List<EnrollmentDtos.RoundScopeDTO> list) {
        return Result.ok(service.saveScopes(id, list));
    }

    @GetMapping("/rounds/{id}/classes")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> roundClasses(@PathVariable Long id) {
        return Result.ok(service.roundClasses(id));
    }

    @PutMapping("/rounds/{id}/classes")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> saveRoundClasses(@PathVariable Long id,
                                                              @RequestBody List<EnrollmentDtos.RoundClassDTO> list) {
        return Result.ok(service.saveRoundClasses(id, list));
    }

    @GetMapping("/rounds/{id}/statistics")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> statistics(@PathVariable Long id) {
        return Result.ok(service.statistics(id));
    }

    // ==================== 开放班 ====================

    @GetMapping("/offerings")
    @PreAuthorize(STUDENT)
    public Result<List<Map<String, Object>>> offerings(@RequestParam(required = false) Long roundId,
                                                       @RequestParam(required = false) String keyword,
                                                       @RequestParam(required = false) Long termId) {
        return Result.ok(service.offerings(roundId, keyword, termId));
    }

    @GetMapping("/offerings/{classId}")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> offering(@PathVariable Long classId) {
        return Result.ok(service.offeringDetail(classId));
    }

    // ==================== 选课 ====================

    @PostMapping("/selections/check")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> check(@Valid @RequestBody EnrollmentDtos.SelectionCheckDTO dto) {
        return Result.ok(service.check(dto));
    }

    @PostMapping("/selections")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> select(@Valid @RequestBody EnrollmentDtos.SelectionCreateDTO dto) {
        return Result.ok(service.select(dto));
    }

    @GetMapping("/selections")
    @PreAuthorize(STUDENT)
    public Result<PageResult<Map<String, Object>>> selections(
            @RequestParam(required = false) Long termId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(service.mySelections(termId, status, pageNum, pageSize));
    }

    @GetMapping("/selections/{id}")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> selection(@PathVariable Long id) {
        return Result.ok(service.selectionDetail(id));
    }

    @PostMapping("/selections/{id}/withdraw")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> withdraw(@PathVariable Long id,
                                                @Valid @RequestBody EnrollmentDtos.WithdrawApplyDTO dto) {
        return Result.ok(service.withdraw(id, dto.getReason()));
    }

    @DeleteMapping("/selections/{id}")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> directWithdraw(@PathVariable Long id) {
        return Result.ok(service.withdraw(id, "学生直接退选"));
    }

    @GetMapping("/withdraw-applies")
    @PreAuthorize("isAuthenticated()")
    public Result<PageResult<Map<String, Object>>> withdrawApplies(
            @RequestParam(required = false) Long termId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(service.withdrawApplies(termId, status, pageNum, pageSize));
    }

    @PostMapping("/withdraw-applies/{id}/audit")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> auditWithdraw(@PathVariable Long id,
                                                     @Valid @RequestBody EnrollmentDtos.WithdrawAuditDTO dto) {
        return Result.ok(service.auditWithdraw(id, Boolean.TRUE.equals(dto.getApproved()), dto.getRejectReason()));
    }

    // ==================== 抽签 ====================

    @GetMapping("/lottery-results")
    @PreAuthorize("isAuthenticated()")
    public Result<PageResult<Map<String, Object>>> lotteryResults(
            @RequestParam(required = false) Long roundId,
            @RequestParam(required = false) Long classId,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(service.lotteryResults(roundId, classId, pageNum, pageSize));
    }

    @PostMapping("/rounds/{id}/lottery")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> lottery(@PathVariable Long id) {
        return Result.ok(service.lottery(id));
    }

    // ==================== 课表 ====================

    @GetMapping("/timetable")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> timetable(@RequestParam(required = false) Long termId,
                                                 @RequestParam(required = false) String type) {
        return Result.ok(service.timetable(termId, type));
    }

    @GetMapping("/timetable/week")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> weekTimetable(@RequestParam(required = false) Long termId,
                                                     @RequestParam(defaultValue = "1") int weekNo) {
        return Result.ok(service.weekTimetable(termId, weekNo));
    }

    @GetMapping("/timetable/major")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> majorTimetable(@RequestParam Long majorId,
                                                      @RequestParam(required = false) Integer gradeYear,
                                                      @RequestParam(required = false) Long termId) {
        return Result.ok(service.majorTimetable(majorId, gradeYear, termId));
    }

    @GetMapping("/timetable/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> exportTimetable(@RequestParam(required = false) Long termId) {
        Map<String, Object> data = service.timetable(termId, null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) data.get("items");
        StringBuilder csv = new StringBuilder("课程名称,学分,教师,时间,教室,周次\n");
        for (Map<String, Object> item : items) {
            csv.append(csv(item.get("courseName"))).append(',')
                    .append(csv(item.get("credit"))).append(',')
                    .append(csv(item.get("teacherNames"))).append(',')
                    .append(csv(item.get("timeSlot"))).append(',')
                    .append(csv(item.get("classroom"))).append(',')
                    .append(csv(item.get("weekStart"))).append('-')
                    .append(csv(item.get("weekEnd"))).append('\n');
        }
        byte[] bytes = ("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv;charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment().filename("timetable.csv").build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    private String csv(Object value) {
        if (value == null) {
            return "";
        }
        return "\"" + value.toString().replace("\"", "\"\"") + "\"";
    }
}