package com.fdzcxy.jwc.academic.portal.controller;

import com.fdzcxy.jwc.academic.portal.dto.ContactUpdateDTO;
import com.fdzcxy.jwc.academic.portal.service.CreditLedgerService;
import com.fdzcxy.jwc.academic.portal.service.GpaSnapshotService;
import com.fdzcxy.jwc.academic.portal.service.PortalService;
import com.fdzcxy.jwc.academic.portal.service.ProgramQueryService;
import com.fdzcxy.jwc.academic.portal.service.ProgramResolver;
import com.fdzcxy.jwc.academic.portal.service.RequirementService;
import com.fdzcxy.jwc.academic.portal.service.TeacherProfileService;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.CreditLedgerVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.CreditSummaryVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ProfileVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.ProgramVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.PublicElectiveVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.RequirementVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.StudyProgressVO;
import com.fdzcxy.jwc.academic.portal.vo.PortalVos.TeacherProfileVO;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 模块 1：基础信息 / 个人中心。所有查询以 JWT 当前用户为准，不接收 studentId/teacherId。
 */
@RestController
@RequestMapping("/api/portal")
@RequiredArgsConstructor
public class PortalController {

    private final PortalService portalService;
    private final ProgramResolver programResolver;
    private final ProgramQueryService programQueryService;
    private final RequirementService requirementService;
    private final CreditLedgerService creditLedgerService;
    private final GpaSnapshotService gpaSnapshotService;
    private final TeacherProfileService teacherProfileService;

    /** 接口 1：个人信息。学生/教师共用。 */
    @GetMapping("/profile")
    @PreAuthorize("hasAnyRole('STUDENT','TEACHER')")
    public Result<ProfileVO> profile() {
        return Result.ok(portalService.getProfile());
    }

    /** 接口 2：修改联系方式。仅学生。 */
    @PutMapping("/profile/contact")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Void> updateContact(@Valid @RequestBody ContactUpdateDTO dto) {
        portalService.updateContact(dto);
        return Result.ok();
    }

    /** 接口 3：我的培养计划，可按学期过滤。 */
    @GetMapping("/program")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<ProgramVO> program(@RequestParam(required = false) Integer termNo) {
        Map<String, Object> student = portalService.requireStudent();
        Map<String, Object> currentTerm = portalService.currentTerm();
        Map<String, Object> program = programResolver.resolve(student, currentTerm);
        return Result.ok(programQueryService.getMyProgram(student, program, currentTerm, termNo));
    }

    /** 接口 4：分类学分要求。 */
    @GetMapping("/program/requirements")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<RequirementVO> requirements() {
        Map<String, Object> student = portalService.requireStudent();
        Map<String, Object> program = programResolver.resolve(student, portalService.currentTerm());
        return Result.ok(requirementService.getRequirements(program));
    }

    /** 接口 5：学分账本（重算并落缓存）。 */
    @GetMapping("/credit-ledger")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<CreditLedgerVO> creditLedger() {
        Map<String, Object> student = portalService.requireStudent();
        Map<String, Object> program = programResolver.resolve(student, portalService.currentTerm());
        return Result.ok(creditLedgerService.rebuild(student, program).ledger());
    }

    /** 接口 6：学分汇总（与账本同一次计算）。 */
    @GetMapping("/credit-ledger/summary")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<CreditSummaryVO> creditSummary() {
        Map<String, Object> student = portalService.requireStudent();
        Map<String, Object> program = programResolver.resolve(student, portalService.currentTerm());
        return Result.ok(creditLedgerService.rebuild(student, program).summary());
    }

    /** 接口 7：院选课要求与明细。 */
    @GetMapping("/public-elective-requirement")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<PublicElectiveVO> publicElective() {
        Map<String, Object> student = portalService.requireStudent();
        Map<String, Object> program = programResolver.resolve(student, portalService.currentTerm());
        return Result.ok(requirementService.getPublicElective(student, program));
    }

    /** 接口 8：学业进度（GPA、预警、学期历史）。 */
    @GetMapping("/study-progress")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<StudyProgressVO> studyProgress() {
        Map<String, Object> student = portalService.requireStudent();
        return Result.ok(gpaSnapshotService.getOrRebuild(student, portalService.currentTerm()));
    }

    /** 接口 9：教师当前学期任课与课表。 */
    @GetMapping("/teacher-profile")
    @PreAuthorize("hasRole('TEACHER')")
    public Result<TeacherProfileVO> teacherProfile() {
        return Result.ok(teacherProfileService.getByUserId(SecurityUtils.getUserId()));
    }
}