package com.fdzcxy.jwc.system.controller;

import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.log.OperLog;
import com.fdzcxy.jwc.system.service.SysMenuService;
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
 * 菜单管理接口。current 给前端动态路由，其余仅管理员可维护。
 */
@RestController
@RequestMapping("/api/system/menus")
@RequiredArgsConstructor
public class SysMenuController {

    private final SysMenuService menuService;

    @GetMapping("/tree")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public Result<List<SystemVos.MenuVO>> tree() {
        return Result.ok(menuService.tree());
    }

    @GetMapping("/current")
    public Result<List<SystemVos.MenuVO>> current() {
        return Result.ok(menuService.currentMenus());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public Result<SystemVos.MenuVO> detail(@PathVariable Long id) {
        return Result.ok(menuService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @OperLog(title = "新增菜单", businessType = "INSERT")
    public Result<Long> create(@Valid @RequestBody SystemDtos.MenuSaveDTO dto) {
        return Result.ok(menuService.create(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @OperLog(title = "编辑菜单", businessType = "UPDATE")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SystemDtos.MenuSaveDTO dto) {
        menuService.update(id, dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    @OperLog(title = "删除菜单", businessType = "DELETE")
    public Result<Void> delete(@PathVariable Long id) {
        menuService.delete(id);
        return Result.ok();
    }
}
