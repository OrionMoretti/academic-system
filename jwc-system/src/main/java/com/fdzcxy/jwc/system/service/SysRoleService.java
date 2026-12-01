package com.fdzcxy.jwc.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.entity.SysRole;
import com.fdzcxy.jwc.system.entity.SysRoleDept;
import com.fdzcxy.jwc.system.entity.SysRoleMenu;
import com.fdzcxy.jwc.system.mapper.SysRoleDeptMapper;
import com.fdzcxy.jwc.system.mapper.SysRoleMapper;
import com.fdzcxy.jwc.system.mapper.SysRoleMenuMapper;
import com.fdzcxy.jwc.system.mapper.SysUserRoleMapper;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 角色管理。内置角色不可删除，角色编码不可修改；分配关系物理删旧再插入。
 */
@Service
@RequiredArgsConstructor
public class SysRoleService {

    private static final Set<String> DATA_SCOPES = Set.of("ALL", "DEPT", "DEPT_AND_CHILD", "SELF", "CUSTOM");

    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysRoleDeptMapper roleDeptMapper;

    public PageResult<SystemVos.RoleVO> page(SystemDtos.RoleQuery query) {
        Page<SysRole> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(SysRole::getRoleCode, query.getKeyword())
                        .or().like(SysRole::getRoleName, query.getKeyword()))
                .eq(query.getStatus() != null, SysRole::getStatus, query.getStatus())
                .orderByAsc(SysRole::getSortNo).orderByAsc(SysRole::getId);
        Page<SysRole> result = roleMapper.selectPage(page, wrapper);
        List<SystemVos.RoleVO> records = result.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(records, result.getTotal(), query.getPageNum(), query.getPageSize());
    }

    public List<SystemVos.RoleVO> options() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getStatus, 1).orderByAsc(SysRole::getSortNo))
                .stream().map(this::toVO).toList();
    }

    public SystemVos.RoleVO detail(Long id) {
        return toVO(require(id));
    }

    @Transactional
    public Long create(SystemDtos.RoleSaveDTO dto) {
        validate(dto);
        if (roleMapper.selectCount(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, dto.getRoleCode())) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "角色编码已存在");
        }
        SysRole role = new SysRole();
        role.setRoleCode(dto.getRoleCode().trim());
        role.setRoleName(dto.getRoleName());
        role.setDataScope(dto.getDataScope());
        role.setIsBuiltin(0);
        role.setSortNo(dto.getSortNo());
        role.setStatus(dto.getStatus());
        role.setRemark(dto.getRemark());
        roleMapper.insert(role);
        if (dto.getMenuIds() != null) {
            assignMenus(role.getId(), dto.getMenuIds());
        }
        if (dto.getDeptIds() != null) {
            assignDepts(role.getId(), dto.getDeptIds());
        }
        return role.getId();
    }

    @Transactional
    public void update(Long id, SystemDtos.RoleSaveDTO dto) {
        SysRole role = require(id);
        validate(dto);
        if (!role.getRoleCode().equals(dto.getRoleCode())
                && roleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, dto.getRoleCode()).ne(SysRole::getId, id)) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "角色编码已存在");
        }
        if (Integer.valueOf(1).equals(role.getIsBuiltin()) && !role.getRoleCode().equals(dto.getRoleCode())) {
            throw new BizException(ErrorCode.BIZ_RULE, "内置角色编码不能修改");
        }
        role.setRoleCode(dto.getRoleCode().trim());
        role.setRoleName(dto.getRoleName());
        role.setDataScope(dto.getDataScope());
        role.setSortNo(dto.getSortNo());
        role.setStatus(dto.getStatus());
        role.setRemark(dto.getRemark());
        roleMapper.updateById(role);
        if (dto.getMenuIds() != null) {
            assignMenus(id, dto.getMenuIds());
        }
        if (dto.getDeptIds() != null) {
            assignDepts(id, dto.getDeptIds());
        }
    }

    @Transactional
    public void delete(Long id) {
        SysRole role = require(id);
        if (Integer.valueOf(1).equals(role.getIsBuiltin())) {
            throw new BizException(ErrorCode.BIZ_RULE, "内置角色不能删除");
        }
        if (userRoleMapper.countByRoleId(id) > 0) {
            throw new BizException(ErrorCode.DATA_REFERENCED, "角色已分配给用户，不能删除");
        }
        roleMapper.deleteById(id);
        roleMenuMapper.deleteByRoleId(id);
        roleDeptMapper.deleteByRoleId(id);
    }

    @Transactional
    public void assignMenus(Long roleId, List<Long> menuIds) {
        require(roleId);
        roleMenuMapper.deleteByRoleId(roleId);
        if (menuIds == null) return;
        for (Long menuId : menuIds) {
            SysRoleMenu relation = new SysRoleMenu();
            relation.setRoleId(roleId);
            relation.setMenuId(menuId);
            roleMenuMapper.insert(relation);
        }
    }

    @Transactional
    public void assignDepts(Long roleId, List<Long> deptIds) {
        require(roleId);
        roleDeptMapper.deleteByRoleId(roleId);
        if (deptIds == null) return;
        for (Long deptId : deptIds) {
            SysRoleDept relation = new SysRoleDept();
            relation.setRoleId(roleId);
            relation.setDeptId(deptId);
            roleDeptMapper.insert(relation);
        }
    }

    private void validate(SystemDtos.RoleSaveDTO dto) {
        if (!DATA_SCOPES.contains(dto.getDataScope())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "数据范围不合法");
        }
    }

    private SysRole require(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "角色不存在");
        }
        return role;
    }

    private SystemVos.RoleVO toVO(SysRole role) {
        SystemVos.RoleVO vo = new SystemVos.RoleVO();
        vo.setId(role.getId());
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setDataScope(role.getDataScope());
        vo.setIsBuiltin(role.getIsBuiltin());
        vo.setSortNo(role.getSortNo());
        vo.setStatus(role.getStatus());
        vo.setRemark(role.getRemark());
        vo.setMenuIds(new ArrayList<>(roleMenuMapper.selectMenuIds(role.getId())));
        vo.setDeptIds(new ArrayList<>(roleDeptMapper.selectDeptIds(role.getId())));
        vo.setCreateTime(role.getCreateTime());
        return vo;
    }
}
