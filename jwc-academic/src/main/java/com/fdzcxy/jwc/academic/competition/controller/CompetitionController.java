package com.fdzcxy.jwc.academic.competition.controller;

import com.fdzcxy.jwc.academic.competition.dto.CompetitionDtos;
import com.fdzcxy.jwc.academic.competition.service.CompetitionAwardService;
import com.fdzcxy.jwc.academic.competition.service.CompetitionService;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 竞赛与竞赛学分接口。
 */
@RestController
@RequestMapping("/api/competitions")
public class CompetitionController {

    private static final String ADMIN = "hasAnyRole('SUPER_ADMIN','ACADEMIC_ADMIN','DEPT_SECRETARY','ADMIN','ACADEMIC','SECRETARY')";

    private final CompetitionService competitionService;
    private final CompetitionAwardService awardService;

    public CompetitionController(CompetitionService competitionService,
                                 CompetitionAwardService awardService) {
        this.competitionService = competitionService;
        this.awardService = awardService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public Result<PageResult<Map<String, Object>>> page(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String competitionType,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(competitionService.page(keyword, competitionType, level, status, pageNum, pageSize));
    }

    @GetMapping("/options")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> options() {
        return Result.ok(competitionService.options());
    }

    @GetMapping("/my/registrations")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<PageResult<Map<String, Object>>> myRegistrations(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(competitionService.myRegistrations(pageNum, pageSize));
    }

    @GetMapping("/my/awards")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Map<String, Object>> myAwards(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(competitionService.listMyAwards(pageNum, pageSize));
    }

    @GetMapping("/my/credits")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<PageResult<Map<String, Object>>> myCredits(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(competitionService.myCreditsPage(pageNum, pageSize));
    }

    @GetMapping("/awards")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> awards(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long competitionId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(awardService.page(keyword, competitionId, status, pageNum, pageSize));
    }

    @GetMapping("/awards/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> awardDetail(@PathVariable Long id) {
        return Result.ok(awardService.detail(id));
    }

    @PostMapping("/awards")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> createAward(@Valid @RequestBody CompetitionDtos.AwardSaveDTO dto) {
        Long id = awardService.create(dto);
        return Result.ok(Map.of("id", id));
    }

    @PostMapping("/awards/{id}/audit")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> auditAward(@PathVariable Long id,
                                                  @Valid @RequestBody CompetitionDtos.DecisionDTO dto) {
        return Result.ok(awardService.audit(id, dto));
    }

    @PostMapping("/awards/{id}/convert")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> convertAward(@PathVariable Long id) {
        return Result.ok(awardService.convert(id));
    }

    @GetMapping("/credit-rules")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> rules(
            @RequestParam(required = false) String competitionType,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(awardService.pageRules(competitionType, status, pageNum, pageSize));
    }

    @PostMapping("/credit-rules")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> createRule(@Valid @RequestBody CompetitionDtos.RuleSaveDTO dto) {
        Long id = awardService.createRule(dto);
        return Result.ok(Map.of("id", id));
    }

    @PutMapping("/credit-rules/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> updateRule(@PathVariable Long id,
                                   @Valid @RequestBody CompetitionDtos.RuleSaveDTO dto) {
        awardService.updateRule(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/credit-rules/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> deleteRule(@PathVariable Long id) {
        awardService.deleteRule(id);
        return Result.ok();
    }

    @GetMapping("/credit-rules/calculate")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> calculate(
            @RequestParam String competitionType,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String competitionLevel,
            @RequestParam String awardLevel,
            @RequestParam(required = false) Integer year) {
        return Result.ok(awardService.calculate(competitionType,
                level != null ? level : competitionLevel, awardLevel, year));
    }

    @GetMapping("/credit-rules/options")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> ruleOptions() {
        return Result.ok(awardService.ruleOptions());
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(competitionService.detail(id));
    }

    @PostMapping
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> create(@Valid @RequestBody CompetitionDtos.CompetitionSaveDTO dto) {
        Long id = competitionService.create(dto);
        return Result.ok(Map.of("id", id));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> update(@PathVariable Long id,
                               @Valid @RequestBody CompetitionDtos.CompetitionSaveDTO dto) {
        competitionService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(ADMIN)
    public Result<Void> delete(@PathVariable Long id) {
        competitionService.delete(id);
        return Result.ok();
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize(ADMIN)
    public Result<Void> publish(@PathVariable Long id) {
        competitionService.publish(id);
        return Result.ok();
    }

    @PostMapping("/{id}/close")
    @PreAuthorize(ADMIN)
    public Result<Void> close(@PathVariable Long id) {
        competitionService.close(id);
        return Result.ok();
    }

    @PostMapping("/{id}/finish")
    @PreAuthorize(ADMIN)
    public Result<Void> finish(@PathVariable Long id) {
        competitionService.finish(id);
        return Result.ok();
    }

    @GetMapping("/{id}/registrations")
    @PreAuthorize(ADMIN)
    public Result<PageResult<Map<String, Object>>> registrations(
            @PathVariable Long id,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(competitionService.registrations(id, keyword, status, pageNum, pageSize));
    }

    @GetMapping("/{id}/statistics")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> statistics(@PathVariable Long id) {
        return Result.ok(competitionService.statistics(id));
    }

    @GetMapping("/{id}/eligible")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Map<String, Object>> eligible(@PathVariable Long id) {
        return Result.ok(competitionService.eligible(id));
    }

    @PostMapping("/{id}/registrations")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Map<String, Object>> register(@PathVariable Long id,
                                               @Valid @RequestBody CompetitionDtos.RegistrationSaveDTO dto) {
        return Result.ok(competitionService.register(id, dto));
    }

    @PostMapping("/registrations/{id}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    public Result<Void> cancelRegistration(@PathVariable Long id) {
        competitionService.cancelRegistration(id);
        return Result.ok();
    }

    @GetMapping("/registrations/{id}")
    @PreAuthorize(ADMIN)
    public Result<Map<String, Object>> registrationDetail(@PathVariable Long id) {
        return Result.ok(competitionService.registrationDetail(id));
    }

    @PostMapping("/registrations/{id}/audit")
    @PreAuthorize(ADMIN)
    public Result<Void> auditRegistration(@PathVariable Long id,
                                          @Valid @RequestBody CompetitionDtos.DecisionDTO dto) {
        competitionService.auditRegistration(id, dto);
        return Result.ok();
    }
}