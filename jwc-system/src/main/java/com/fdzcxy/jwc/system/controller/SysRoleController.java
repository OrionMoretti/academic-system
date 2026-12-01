package com.fdzcxy.jwc.system.controller;

import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.log.OperLog;
import com.fdzcxy.jwc.system.service.SysRoleService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色管理接口。内置角色不可删除、编码不可改；分配菜单/院系采用物理删旧再插入。
 */
@RestController
@RequestMapping("/api/system/roles")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class SysRoleController {

    private final SysRoleService roleService;

    @GetMapping("/page")
    public Result<PageResult<SystemVos.RoleVO>> page(SystemDtos.RoleQuery query) {
        return Result.ok(roleService.page(query));
    }

    @GetMapping("/options")
    public Result<List<SystemVos.RoleVO>> options() {
        return Result.ok(roleService.options());
    }

    @GetMapping("/{id}")
    public Result<SystemVos.RoleVO> detail(@PathVariable Long id) {
        return Result.ok(roleService.detail(id));
    }

    @PostMapping
    @OperLog(title = "新增角色", businessType = "INSERT")
    public Result<Long> create(@Valid @RequestBody SystemDtos.RoleSaveDTO dto) {
        return Result.ok(roleService.create(dto));
    }

    @PutMapping("/{id}")
    @OperLog(title = "编辑角色", businessType = "UPDATE")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SystemDtos.RoleSaveDTO dto) {
        roleService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @OperLog(title = "删除角色", businessType = "DELETE")
    public Result<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return Result.ok();
    }

    @PutMapping("/{id}/menus")
    @OperLog(title = "分配角色菜单", businessType = "GRANT")
    public Result<Void> menus(@PathVariable Long id, @RequestBody List<Long> menuIds) {
        roleService.assignMenus(id, menuIds);
        return Result.ok();
    }

    @PutMapping("/{id}/depts")
    @OperLog(title = "分配角色数据范围", businessType = "GRANT")
    public Result<Void> depts(@PathVariable Long id, @RequestBody List<Long> deptIds) {
        roleService.assignDepts(id, deptIds);
        return Result.ok();
    }
}
