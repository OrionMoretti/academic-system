package com.fdzcxy.jwc.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.entity.SysMenu;
import com.fdzcxy.jwc.system.mapper.SysMenuMapper;
import com.fdzcxy.jwc.system.mapper.SysRoleMenuMapper;
import com.fdzcxy.jwc.system.support.SystemSupport;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 菜单管理。菜单树由 parent_id 递归构建；当前用户菜单按角色查询。
 */
@Service
@RequiredArgsConstructor
public class SysMenuService {

    private static final Set<String> TYPES = Set.of("DIR", "MENU", "BUTTON");

    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SystemSupport support;

    public List<SystemVos.MenuVO> tree() {
        List<SysMenu> menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getParentId).orderByAsc(SysMenu::getSortNo));
        return support.toMenuTree(menus);
    }

    /** 当前登录人可见菜单，给前端动态路由。 */
    public List<SystemVos.MenuVO> currentMenus() {
        List<SysMenu> menus;
        if (support.isSuperAdmin()) {
            menus = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                    .eq(SysMenu::getStatus, 1).eq(SysMenu::getVisible, 1)
                    .in(SysMenu::getMenuType, "DIR", "MENU")
                    .orderByAsc(SysMenu::getSortNo));
        } else {
            menus = menuMapper.selectMenusByUserId(support.currentUserId());
        }
        return support.toMenuTree(menus);
    }

    public SystemVos.MenuVO detail(Long id) {
        return support.toMenuVO(require(id));
    }

    @Transactional
    public Long create(SystemDtos.MenuSaveDTO dto) {
        validate(dto);
        SysMenu menu = new SysMenu();
        copy(menu, dto);
        menuMapper.insert(menu);
        return menu.getId();
    }

    @Transactional
    public void update(Long id, SystemDtos.MenuSaveDTO dto) {
        SysMenu menu = require(id);
        validate(dto);
        if (id.equals(dto.getParentId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "父菜单不能是自己");
        }
        copy(menu, dto);
        menuMapper.updateById(menu);
    }

    @Transactional
    public void delete(Long id) {
        require(id);
        long children = menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>().eq(SysMenu::getParentId, id));
        if (children > 0) {
            throw new BizException(ErrorCode.DATA_REFERENCED, "存在子菜单，不能删除");
        }
        menuMapper.deleteById(id);
        roleMenuMapper.deleteByMenuId(id);
    }

    private void copy(SysMenu menu, SystemDtos.MenuSaveDTO dto) {
        menu.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        menu.setMenuName(dto.getMenuName());
        menu.setMenuType(dto.getMenuType());
        menu.setPath(dto.getPath());
        menu.setComponent(dto.getComponent());
        menu.setQueryParam(dto.getQueryParam());
        menu.setPerm(dto.getPerm());
        menu.setIcon(dto.getIcon());
        menu.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        menu.setVisible(dto.getVisible() == null ? 1 : dto.getVisible());
        menu.setKeepAlive(dto.getKeepAlive() == null ? 0 : dto.getKeepAlive());
        menu.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        menu.setRemark(dto.getRemark());
    }

    private void validate(SystemDtos.MenuSaveDTO dto) {
        if (!TYPES.contains(dto.getMenuType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "菜单类型不合法");
        }
    }

    private SysMenu require(Long id) {
        SysMenu menu = menuMapper.selectById(id);
        if (menu == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "菜单不存在");
        }
        return menu;
    }
}
