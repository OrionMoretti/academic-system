package com.fdzcxy.jwc.system.controller;

import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.log.OperLog;
import com.fdzcxy.jwc.system.service.SysUserService;
import com.fdzcxy.jwc.system.vo.SystemVos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

import java.util.List;

/**
 * 用户管理接口。仅超级管理员/管理员可访问。
 */
@RestController
@RequestMapping("/api/system/users")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class SysUserController {

    private final SysUserService userService;

    @GetMapping("/page")
    public Result<PageResult<SystemVos.UserVO>> page(SystemDtos.UserQuery query) {
        return Result.ok(userService.page(query));
    }

    @GetMapping("/{id}")
    public Result<SystemVos.UserVO> detail(@PathVariable Long id) {
        return Result.ok(userService.detail(id));
    }

    @PostMapping
    @OperLog(title = "新增用户", businessType = "INSERT")
    public Result<Long> create(@Valid @RequestBody SystemDtos.UserSaveDTO dto) {
        return Result.ok(userService.create(dto));
    }

    @PutMapping("/{id}")
    @OperLog(title = "编辑用户", businessType = "UPDATE")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SystemDtos.UserSaveDTO dto) {
        userService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @OperLog(title = "删除用户", businessType = "DELETE")
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return Result.ok();
    }

    @PutMapping("/{id}/status")
    @OperLog(title = "修改用户状态", businessType = "UPDATE")
    public Result<Void> status(@PathVariable Long id, @RequestParam Integer status) {
        userService.updateStatus(id, status);
        return Result.ok();
    }

    @PutMapping("/{id}/reset-password")
    @OperLog(title = "重置用户密码", businessType = "UPDATE")
    public Result<Void> resetPassword(@PathVariable Long id) {
        userService.resetPassword(id);
        return Result.ok();
    }

    @PutMapping("/{id}/roles")
    @OperLog(title = "分配用户角色", businessType = "GRANT")
    public Result<Void> roles(@PathVariable Long id, @RequestBody List<Long> roleIds) {
        userService.assignRoles(id, roleIds);
        return Result.ok();
    }
}
