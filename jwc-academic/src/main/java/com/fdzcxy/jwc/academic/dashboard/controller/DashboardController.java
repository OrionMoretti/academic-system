package com.fdzcxy.jwc.academic.dashboard.controller;

import com.fdzcxy.jwc.academic.dashboard.service.DashboardService;
import com.fdzcxy.jwc.academic.dashboard.vo.DashboardVos;
import com.fdzcxy.jwc.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 模块 13 管理端数据看板接口。
 *
 * <p>权限：超级管理员、教务管理员、系部教学秘书。系部角色在 Service 内自动按 dept_id 收窄范围。</p>
 */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/stats")
    public Result<DashboardVos.StatVO> stats() {
        return Result.ok(dashboardService.adminStats());
    }

    @GetMapping("/selection-heat")
    public Result<List<DashboardVos.HeatVO>> selectionHeat(
            @RequestParam(defaultValue = "8") int limit) {
        return Result.ok(dashboardService.selectionHeat(limit));
    }

    @GetMapping("/grade-distribution")
    public Result<List<DashboardVos.BucketVO>> gradeDistribution() {
        return Result.ok(dashboardService.gradeDistribution());
    }

    @GetMapping("/gpa-distribution")
    public Result<List<DashboardVos.BucketVO>> gpaDistribution() {
        return Result.ok(dashboardService.gpaDistribution());
    }

    @GetMapping("/retake-trend")
    public Result<List<DashboardVos.TrendVO>> retakeTrend() {
        return Result.ok(dashboardService.retakeTrend());
    }

    @GetMapping("/warnings")
    public Result<DashboardVos.WarningSummaryVO> warnings() {
        return Result.ok(dashboardService.warningSummary());
    }

    @GetMapping("/pass-rate")
    public Result<DashboardVos.PassRateVO> passRate() {
        return Result.ok(dashboardService.passRate());
    }

    @GetMapping("/credit-structure")
    public Result<List<DashboardVos.CreditCategoryVO>> creditStructure() {
        return Result.ok(dashboardService.creditStructure());
    }
}