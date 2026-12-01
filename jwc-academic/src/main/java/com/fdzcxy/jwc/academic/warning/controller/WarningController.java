package com.fdzcxy.jwc.academic.warning.controller;

import com.fdzcxy.jwc.academic.warning.dto.WarningDtos;
import com.fdzcxy.jwc.academic.warning.service.WarningService;
import com.fdzcxy.jwc.common.api.PageQuery;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 学业预警接口。
 */
@RestController
@RequestMapping("/api/warnings")
public class WarningController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";
    private static final String STUDENT = "hasRole('STUDENT')";

    private final WarningService warningService;

    public WarningController(WarningService warningService) {
        this.warningService = warningService;
    }

    private PageQuery page(Integer pageNum, Integer pageSize) {
        PageQuery q = new PageQuery();
        q.setPageNum(pageNum == null ? 1 : pageNum);
        q.setPageSize(pageSize == null ? 10 : pageSize);
        return q;
    }

    /** 批次分页。 */
    @GetMapping("/batches")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> batches(@RequestParam(required = false) Integer pageNum,
                                                           @RequestParam(required = false) Integer pageSize,
                                                           @RequestParam(required = false) Long termId,
                                                           @RequestParam(required = false) String batchType,
                                                           @RequestParam(required = false) String status) {
        return Result.ok(warningService.listBatches(page(pageNum, pageSize), termId, batchType, status));
    }

    /** 手动跑批。 */
    @PostMapping("/batches/run")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> run(@Valid @RequestBody WarningDtos.RunBatchDTO dto) {
        return Result.ok(warningService.runBatch(dto));
    }

    /** 批次详情。 */
    @GetMapping("/batches/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> batch(@PathVariable Long id) {
        return Result.ok(warningService.getBatch(id));
    }

    /** 预警记录分页。 */
    @GetMapping("/records")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> records(@RequestParam(required = false) Integer pageNum,
                                                           @RequestParam(required = false) Integer pageSize,
                                                           @RequestParam(required = false) Long batchId,
                                                           @RequestParam(required = false) Long termId,
                                                           @RequestParam(required = false) String warnType,
                                                           @RequestParam(required = false) String level,
                                                           @RequestParam(required = false) String status,
                                                           @RequestParam(required = false) String studentNo) {
        return Result.ok(warningService.listRecords(page(pageNum, pageSize), batchId, termId, warnType, level, status, studentNo));
    }

    /** 学生本人预警。 */
    @GetMapping("/my")
    @PreAuthorize(STUDENT)
    public Result<PageResult<Map<String, Object>>> my(@RequestParam(required = false) Integer pageNum,
                                                      @RequestParam(required = false) Integer pageSize) {
        return Result.ok(warningService.myWarnings(page(pageNum, pageSize)));
    }

    /** 预警详情。 */
    @GetMapping("/records/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> record(@PathVariable Long id) {
        return Result.ok(warningService.getRecord(id));
    }

    /** 登记跟进。 */
    @PostMapping("/records/{id}/handles")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> addHandle(@PathVariable Long id,
                                                 @Valid @RequestBody WarningDtos.HandleDTO dto) {
        return Result.ok(warningService.addHandle(id, dto));
    }

    /** 更新预警状态。 */
    @PutMapping("/records/{id}/status")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> updateStatus(@PathVariable Long id,
                                                    @Valid @RequestBody WarningDtos.StatusDTO dto) {
        return Result.ok(warningService.updateStatus(id, dto));
    }

    /** 补发通知。 */
    @PostMapping("/records/{id}/notices")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> addNotice(@PathVariable Long id,
                                                 @Valid @RequestBody WarningDtos.NoticeDTO dto) {
        return Result.ok(warningService.addNotice(id, dto));
    }

    /** 通知列表。 */
    @GetMapping("/records/{id}/notices")
    @PreAuthorize(ADMIN)
    public Result<List<Map<String, Object>>> notices(@PathVariable Long id) {
        return Result.ok(warningService.listNotices(id));
    }

    /** 预警统计。 */
    @GetMapping("/summary")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> summary(@RequestParam(required = false) Long termId) {
        return Result.ok(warningService.summary(termId));
    }
}