package com.fdzcxy.jwc.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.system.dto.SystemDtos;
import com.fdzcxy.jwc.system.entity.SysRole;
import com.fdzcxy.jwc.system.entity.SysUser;
import com.fdzcxy.jwc.system.entity.SysUserRole;
import com.fdzcxy.jwc.system.mapper.SysRoleMapper;
import com.fdzcxy.jwc.system.mapper.SysUserMapper;
import com.fdzcxy.jwc.system.mapper.SysUserRoleMapper;
import com.fdzcxy.jwc.system.support.SystemSupport;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 用户管理。
 *
 * <p>安全规则：不能删除/停用自己；不能删除/停用最后一个启用超管；
 * 用户名、手机号逻辑唯一；重置密码统一 123456；角色分配采用物理删旧再插入。</p>
 */
@Service
@RequiredArgsConstructor
public class SysUserService {

    private static final String DEFAULT_PASSWORD = "123456";
    private static final Set<String> USER_TYPES = Set.of("ADMIN", "ACADEMIC", "SECRETARY", "TEACHER", "STUDENT", "OTHER");

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final SystemSupport support;

    public PageResult<SystemVos.UserVO> page(SystemDtos.UserQuery query) {
        Page<SysUser> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(SysUser::getUsername, query.getKeyword())
                        .or().like(SysUser::getRealName, query.getKeyword()))
                .eq(StringUtils.hasText(query.getUserType()), SysUser::getUserType, query.getUserType())
                .eq(query.getDeptId() != null, SysUser::getDeptId, query.getDeptId())
                .eq(query.getStatus() != null, SysUser::getStatus, query.getStatus())
                .orderByDesc(SysUser::getId);
        Page<SysUser> result = userMapper.selectPage(page, wrapper);
        List<SystemVos.UserVO> records = result.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(records, result.getTotal(), query.getPageNum(), query.getPageSize());
    }

    public SystemVos.UserVO detail(Long id) {
        return toVO(require(id));
    }

    @Transactional
    public Long create(SystemDtos.UserSaveDTO dto) {
        validateType(dto.getUserType());
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername())) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "登录名已存在");
        }
        if (StringUtils.hasText(dto.getPhone()) && userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getPhone, dto.getPhone())) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "手机号已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername().trim());
        user.setPassword(passwordEncoder.encode(StringUtils.hasText(dto.getPassword()) ? dto.getPassword() : DEFAULT_PASSWORD));
        user.setRealName(dto.getRealName());
        user.setUserType(dto.getUserType());
        user.setDeptId(dto.getDeptId());
        user.setPhone(blankToNull(dto.getPhone()));
        user.setEmail(blankToNull(dto.getEmail()));
        user.setGender(dto.getGender() == null ? 0 : dto.getGender());
        user.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        user.setLoginFailCount(0);
        user.setRemark(dto.getRemark());
        userMapper.insert(user);
        assignRoles(user.getId(), dto.getRoleIds());
        return user.getId();
    }

    @Transactional
    public void update(Long id, SystemDtos.UserSaveDTO dto) {
        SysUser user = require(id);
        validateType(dto.getUserType());
        if (!user.getUsername().equals(dto.getUsername()) && userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()).ne(SysUser::getId, id)) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "登录名已存在");
        }
        if (StringUtils.hasText(dto.getPhone()) && userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getPhone, dto.getPhone()).ne(SysUser::getId, id)) > 0) {
            throw new BizException(ErrorCode.DUPLICATE, "手机号已存在");
        }
        user.setUsername(dto.getUsername().trim());
        user.setRealName(dto.getRealName());
        user.setUserType(dto.getUserType());
        user.setDeptId(dto.getDeptId());
        user.setPhone(blankToNull(dto.getPhone()));
        user.setEmail(blankToNull(dto.getEmail()));
        user.setGender(dto.getGender() == null ? 0 : dto.getGender());
        user.setStatus(dto.getStatus() == null ? user.getStatus() : dto.getStatus());
        user.setRemark(dto.getRemark());
        userMapper.updateById(user);
        if (dto.getRoleIds() != null) {
            assignRoles(id, dto.getRoleIds());
        }
    }

    @Transactional
    public void delete(Long id) {
        SysUser target = require(id);
        if (id.equals(support.currentUserId())) {
            throw new BizException(ErrorCode.BIZ_RULE, "不能删除当前登录用户");
        }
        if (hasSuperRole(id) && userMapper.countActiveUsersByRoleCode("SUPER_ADMIN") <= 1) {
            throw new BizException(ErrorCode.BIZ_RULE, "不能删除最后一个超级管理员");
        }
        userMapper.deleteById(target.getId());
        userRoleMapper.deleteByUserId(id);
    }

    public void updateStatus(Long id, Integer status) {
        SysUser target = require(id);
        if (id.equals(support.currentUserId()) && Integer.valueOf(0).equals(status)) {
            throw new BizException(ErrorCode.BIZ_RULE, "不能停用当前登录用户");
        }
        if (Integer.valueOf(0).equals(status) && hasSuperRole(id)
                && userMapper.countActiveUsersByRoleCode("SUPER_ADMIN") <= 1) {
            throw new BizException(ErrorCode.BIZ_RULE, "不能停用最后一个超级管理员");
        }
        target.setStatus(status == null || status != 0 ? 1 : 0);
        userMapper.updateById(target);
    }

    public void resetPassword(Long id) {
        require(id);
        userMapper.updatePassword(id, passwordEncoder.encode(DEFAULT_PASSWORD), LocalDateTime.now(), support.currentUserId());
    }

    @Transactional
    public void assignRoles(Long userId, List<Long> roleIds) {
        require(userId);
        userRoleMapper.deleteByUserId(userId);
        if (roleIds == null) {
            return;
        }
        for (Long roleId : roleIds) {
            if (roleMapper.selectById(roleId) == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "角色不存在: " + roleId);
            }
            SysUserRole relation = new SysUserRole();
            relation.setUserId(userId);
            relation.setRoleId(roleId);
            userRoleMapper.insert(relation);
        }
    }

    private SysUser require(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private boolean hasSuperRole(Long userId) {
        List<String> roles = userMapper.selectRoleCodes(userId);
        return roles.stream().anyMatch(r -> "SUPER_ADMIN".equals(r) || "ADMIN".equals(r));
    }

    private void validateType(String userType) {
        if (!USER_TYPES.contains(userType)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "用户类型不合法");
        }
    }

    private String blankToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    private SystemVos.UserVO toVO(SysUser user) {
        SystemVos.UserVO vo = new SystemVos.UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setUserType(user.getUserType());
        vo.setDeptId(user.getDeptId());
        vo.setDeptName(support.deptName(user.getDeptId()));
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setGender(user.getGender());
        vo.setStatus(user.getStatus());
        vo.setRemark(user.getRemark());
        List<Long> roleIds = new ArrayList<>(userMapper.selectRoleIds(user.getId()));
        vo.setRoleIds(roleIds);
        vo.setRoleNames(new ArrayList<>(userMapper.selectRoleNames(user.getId())));
        vo.setCreateTime(user.getCreateTime());
        return vo;
    }
}
