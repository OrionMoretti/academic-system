package com.fdzcxy.jwc.system.controller;

import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.system.service.SysLogService;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志 / 登录日志查询。超级管理员与教务管理员可看。
 */
@RestController
@RequestMapping("/api/system/logs")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','ACADEMIC_ADMIN')")
public class SysLogController {

    private final SysLogService logService;

    @GetMapping("/oper/page")
    public Result<PageResult<SystemVos.OperLogVO>> operPage(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return Result.ok(logService.operPage(pageNum, Math.min(pageSize, 100), keyword, status, startDate, endDate));
    }

    @GetMapping("/oper/{id}")
    public Result<SystemVos.OperLogVO> operDetail(@PathVariable Long id) {
        return Result.ok(logService.operDetail(id));
    }

    @GetMapping("/login/page")
    public Result<PageResult<SystemVos.LoginLogVO>> loginPage(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return Result.ok(logService.loginPage(pageNum, Math.min(pageSize, 100), keyword, status, startDate, endDate));
    }
}
