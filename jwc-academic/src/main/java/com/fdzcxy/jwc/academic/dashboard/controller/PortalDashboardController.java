package com.fdzcxy.jwc.academic.dashboard.controller;

import com.fdzcxy.jwc.academic.dashboard.service.DashboardService;
import com.fdzcxy.jwc.academic.dashboard.vo.DashboardVos;
import com.fdzcxy.jwc.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 模块 13 师生端个人数据看板接口。
 *
 * <p>学生只返回本人数据；教师返回当前学期任课概览，图表接口对教师返回空列表，
 * 由前端按角色决定展示内容。</p>
 */
@RestController
@RequestMapping("/api/portal/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('STUDENT','TEACHER')")
public class PortalDashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/overview")
    public Result<DashboardVos.PortalOverviewVO> overview() {
        return Result.ok(dashboardService.portalOverview());
    }

    @GetMapping("/gpa-trend")
    public Result<List<DashboardVos.GpaPointVO>> gpaTrend() {
        return Result.ok(dashboardService.portalGpaTrend());
    }

    @GetMapping("/grade-distribution")
    public Result<List<DashboardVos.BucketVO>> gradeDistribution() {
        return Result.ok(dashboardService.portalGradeDistribution());
    }

    @GetMapping("/credits")
    public Result<List<DashboardVos.CreditCategoryVO>> credits() {
        return Result.ok(dashboardService.portalCredits());
    }

    @GetMapping("/warnings")
    public Result<DashboardVos.WarningSummaryVO> warnings() {
        return Result.ok(dashboardService.portalWarnings());
    }
}