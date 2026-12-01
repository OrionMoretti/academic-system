package com.fdzcxy.jwc.system.support;

import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import com.fdzcxy.jwc.system.entity.SysMenu;
import com.fdzcxy.jwc.system.mapper.SysUserMapper;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统管理通用工具：当前用户判断、菜单树构建、院系名查询。
 * 注意：这里不做业务校验，业务校验放在各 Service 中。
 */
@Component
@RequiredArgsConstructor
public class SystemSupport {

    private final SysUserMapper userMapper;

    /** 超级管理员 / 兼容历史 ADMIN 编码。 */
    public boolean isSuperAdmin() {
        LoginUser user = SecurityUtils.getLoginUser();
        return user.getRoles() != null && user.getRoles().stream()
                .anyMatch(r -> "SUPER_ADMIN".equals(r) || "ADMIN".equals(r));
    }

    public Long currentUserId() {
        return SecurityUtils.getUserId();
    }

    public String deptName(Long deptId) {
        if (deptId == null) {
            return null;
        }
        return userMapper.selectDeptName(deptId);
    }

    /** 将扁平菜单列表构建为树；父子关系异常时按根节点处理。 */
    public List<SystemVos.MenuVO> toMenuTree(List<SysMenu> menus) {
        Map<Long, SystemVos.MenuVO> map = new LinkedHashMap<>();
        for (SysMenu m : menus) {
            SystemVos.MenuVO vo = toMenuVO(m);
            map.put(vo.getId(), vo);
        }
        List<SystemVos.MenuVO> roots = new ArrayList<>();
        for (SystemVos.MenuVO vo : map.values()) {
            if (vo.getParentId() == null || vo.getParentId() == 0L || !map.containsKey(vo.getParentId())) {
                roots.add(vo);
            } else {
                map.get(vo.getParentId()).getChildren().add(vo);
            }
        }
        sortTree(roots);
        return roots;
    }

    public SystemVos.MenuVO toMenuVO(SysMenu m) {
        SystemVos.MenuVO vo = new SystemVos.MenuVO();
        vo.setId(m.getId());
        vo.setParentId(m.getParentId());
        vo.setMenuName(m.getMenuName());
        vo.setMenuType(m.getMenuType());
        vo.setPath(m.getPath());
        vo.setComponent(m.getComponent());
        vo.setQueryParam(m.getQueryParam());
        vo.setPerm(m.getPerm());
        vo.setIcon(m.getIcon());
        vo.setSortNo(m.getSortNo());
        vo.setVisible(m.getVisible());
        vo.setKeepAlive(m.getKeepAlive());
        vo.setStatus(m.getStatus());
        vo.setRemark(m.getRemark());
        return vo;
    }

    private void sortTree(List<SystemVos.MenuVO> nodes) {
        nodes.sort(Comparator.comparing(v -> v.getSortNo() == null ? Integer.MAX_VALUE : v.getSortNo()));
        for (SystemVos.MenuVO node : nodes) {
            sortTree(node.getChildren());
        }
    }
}
