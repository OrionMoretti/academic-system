package com.fdzcxy.jwc.academic.application.controller;

import com.fdzcxy.jwc.academic.application.service.ApplicationService;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 十类申请的通用入口。
 *
 * <p>路径中的 type 为业务类型编码，例如 DIRECTION_SPLIT、MAJOR_TRANSFER、
 * CERTIFICATE_PRINT；具体校验和副作用由对应 handler 完成。</p>
 */
@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping("/types")
    public Result<List<Map<String, Object>>> types() {
        return Result.ok(applicationService.types());
    }

    @GetMapping("/my")
    public Result<List<Map<String, Object>>> my(@RequestParam(defaultValue = "100") Integer limit) {
        return Result.ok(applicationService.my(limit));
    }

    @GetMapping("/todo")
    public Result<List<Map<String, Object>>> todo(@RequestParam(defaultValue = "100") Integer limit) {
        return Result.ok(applicationService.todo(limit));
    }

    @GetMapping("/statistics")
    public Result<Map<String, Object>> statistics() {
        return Result.ok(applicationService.statistics());
    }

    @GetMapping("/{type}")
    public Result<PageResult<?>> page(@PathVariable String type,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(defaultValue = "1") Integer pageNum,
                                      @RequestParam(defaultValue = "10") Integer pageSize) {
        Map<String, Object> page = applicationService.page(type, status, pageNum, pageSize);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) page.get("records");
        long total = ((Number) page.get("total")).longValue();
        return Result.ok(PageResult.of(records, total, pageNum, pageSize));
    }

    @GetMapping("/{type}/{id}")
    public Result<Map<String, Object>> detail(@PathVariable String type, @PathVariable Long id) {
        return Result.ok(applicationService.detail(type, id));
    }

    @PostMapping("/{type}")
    public Result<Map<String, Object>> submit(@PathVariable String type,
                                              @RequestBody Map<String, Object> body) {
        return Result.ok(applicationService.submit(type, body));
    }

    @PostMapping("/{type}/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable String type, @PathVariable Long id,
                                 @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null ? null : String.valueOf(body.getOrDefault("reason", ""));
        applicationService.withdraw(type, id, reason);
        return Result.ok();
    }

    @PostMapping("/{type}/{id}/cancel")
    public Result<Void> cancel(@PathVariable String type, @PathVariable Long id) {
        applicationService.cancel(type, id);
        return Result.ok();
    }

    @GetMapping("/{type}/{id}/file")
    public ResponseEntity<byte[]> file(@PathVariable String type, @PathVariable Long id) {
        if (!"CERTIFICATE_PRINT".equalsIgnoreCase(type)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该申请类型没有证明文件");
        }
        byte[] bytes = applicationService.certificateFile(id);
        String filename = "certificate-" + id + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }
}