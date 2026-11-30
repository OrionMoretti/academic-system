package com.fdzcxy.jwc.academic.enrollment.controller;

import com.fdzcxy.jwc.academic.enrollment.dto.EnrollmentDtos;
import com.fdzcxy.jwc.academic.enrollment.service.EnrollmentFinanceService;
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
 * 模块 4 重修/收费/教材接口。
 */
@RestController
@RequestMapping("/api/enrollment")
@RequiredArgsConstructor
public class EnrollmentFinanceController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";
    private static final String STUDENT = "hasRole('STUDENT')";
    /** 学生本人或教务/系部管理人员：账单、教材订单列表管理端也要能看。 */
    private static final String STUDENT_OR_ADMIN = "hasAnyRole('STUDENT','SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final EnrollmentFinanceService service;

    // ==================== 重修 ====================

    @GetMapping("/retake-applies")
    @PreAuthorize("isAuthenticated()")
    public Result<PageResult<Map<String, Object>>> applies(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long termId,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(service.retakeApplies(status, termId, pageNum, pageSize));
    }

    @GetMapping("/retake-applies/eligible-courses")
    @PreAuthorize(STUDENT)
    public Result<List<Map<String, Object>>> eligibleCourses() {
        return Result.ok(service.eligibleCourses());
    }

    @GetMapping("/retake-applies/fee-preview")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> feePreview(@RequestParam Long courseId,
                                                  @RequestParam(required = false) String retakeType) {
        return Result.ok(service.feePreview(courseId, retakeType));
    }

    @GetMapping("/retake-applies/{id}")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(service.retakeDetail(id));
    }

    @PostMapping("/retake-applies")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> apply(@Valid @RequestBody EnrollmentDtos.RetakeApplyDTO dto) {
        return Result.ok(service.applyRetake(dto));
    }

    @PostMapping("/retake-applies/{id}/cancel")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> cancel(@PathVariable Long id) {
        return Result.ok(service.cancelRetake(id));
    }

    @PostMapping("/retake-applies/{id}/audit")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> audit(@PathVariable Long id,
                                             @Valid @RequestBody EnrollmentDtos.RetakeAuditDTO dto) {
        return Result.ok(service.auditRetake(id, dto));
    }

    // ==================== 收费 ====================

    @GetMapping("/fee-bills")
    @PreAuthorize(STUDENT_OR_ADMIN)
    public Result<PageResult<Map<String, Object>>> bills(
            @RequestParam(required = false) Long termId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(service.feeBills(termId, status, pageNum, pageSize));
    }

    @GetMapping("/fee-bills/summary")
    @PreAuthorize(STUDENT_OR_ADMIN)
    public Result<Map<String, Object>> summary() {
        return Result.ok(service.feeSummary());
    }

    @GetMapping("/fee-bills/{id}")
    @PreAuthorize(STUDENT_OR_ADMIN)
    public Result<Map<String, Object>> bill(@PathVariable Long id) {
        return Result.ok(service.feeBillDetail(id));
    }

    @GetMapping("/fee-bills/{id}/items")
    @PreAuthorize(STUDENT_OR_ADMIN)
    public Result<List<Map<String, Object>>> items(@PathVariable Long id) {
        return Result.ok(service.feeItems(id));
    }

    @PostMapping("/fee-bills/{id}/payment-records")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> pay(@PathVariable Long id,
                                           @Valid @RequestBody EnrollmentDtos.PaymentRecordDTO dto) {
        return Result.ok(service.paymentRecord(id, dto));
    }

    @GetMapping("/fee-bills/export")
    @PreAuthorize(STUDENT_OR_ADMIN)
    public ResponseEntity<byte[]> exportBills(@RequestParam(required = false) Long termId) {
        PageResult<Map<String, Object>> page = service.feeBills(termId, null, 1, 100);
        StringBuilder csv = new StringBuilder("账单号,类型,应缴,已缴,状态,截止日期\n");
        for (Map<String, Object> row : page.getRecords()) {
            csv.append(csv(row.get("billNo"))).append(',')
                    .append(csv(row.get("billType"))).append(',')
                    .append(csv(row.get("totalAmount"))).append(',')
                    .append(csv(row.get("paidAmount"))).append(',')
                    .append(csv(row.get("status"))).append(',')
                    .append(csv(row.get("dueDate"))).append('\n');
        }
        byte[] bytes = ("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv;charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment().filename("fee-bills.csv").build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    // ==================== 教材 ====================

    @GetMapping("/textbook-orders")
    @PreAuthorize(STUDENT_OR_ADMIN)
    public Result<List<Map<String, Object>>> textbookOrders() {
        return Result.ok(service.textbookOrders());
    }

    @PostMapping("/textbook-orders")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> createTextbookOrder(@Valid @RequestBody EnrollmentDtos.TextbookOrderDTO dto) {
        return Result.ok(service.createTextbookOrder(dto));
    }

    @PostMapping("/textbook-orders/{id}/cancel")
    @PreAuthorize(STUDENT)
    public Result<Map<String, Object>> cancelTextbookOrder(@PathVariable Long id) {
        return Result.ok(service.cancelTextbookOrder(id));
    }

    @PutMapping("/textbook-orders/{id}/status")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> updateTextbookStatus(@PathVariable Long id,
                                                            @Valid @RequestBody EnrollmentDtos.TextbookStatusDTO dto) {
        return Result.ok(service.updateTextbookStatus(id, dto.getStatus()));
    }

    private String csv(Object value) {
        if (value == null) {
            return "";
        }
        return "\"" + value.toString().replace("\"", "\"\"") + "\"";
    }
}