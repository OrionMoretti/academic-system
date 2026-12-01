package com.fdzcxy.jwc.system.controller;

import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.log.OperLog;
import com.fdzcxy.jwc.system.service.SysRuleConfigAdminService;
import com.fdzcxy.jwc.system.vo.SystemVos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 规则参数管理接口。只允许改值，不允许改 key/type；修改写历史并 version+1。
 */
@RestController
@RequestMapping("/api/system/rule-configs")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class SysRuleConfigController {

    private final SysRuleConfigAdminService ruleConfigService;

    @GetMapping("/groups")
    public Result<List<String>> groups() {
        return Result.ok(ruleConfigService.groups());
    }

    @GetMapping("/page")
    public Result<PageResult<SystemVos.RuleConfigVO>> page(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String group,
            @RequestParam(required = false) String keyword) {
        return Result.ok(ruleConfigService.page(pageNum, Math.min(pageSize, 100), group, keyword));
    }

    @PutMapping("/{id}")
    @OperLog(title = "修改规则参数", businessType = "UPDATE")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SystemDtos.RuleConfigUpdateDTO dto) {
        ruleConfigService.update(id, dto);
        return Result.ok();
    }

    @GetMapping("/{id}/history")
    public Result<List<SystemVos.RuleConfigLogVO>> history(@PathVariable Long id) {
        return Result.ok(ruleConfigService.history(id));
    }
}
