package com.fdzcxy.jwc.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.framework.security.JwtTokenProvider;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import com.fdzcxy.jwc.framework.security.TokenStore;
import com.fdzcxy.jwc.system.dto.LoginDTO;
import com.fdzcxy.jwc.system.dto.PasswordChangeDTO;
import com.fdzcxy.jwc.system.entity.SysUser;
import com.fdzcxy.jwc.system.mapper.SysUserMapper;
import com.fdzcxy.jwc.system.vo.LoginVO;
import com.fdzcxy.jwc.system.vo.SystemVos;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 登录认证服务。
 *
 * <p>安全策略：密码 BCrypt 校验；连续失败 5 次锁定 15 分钟；登录成功签发 JWT 并写入
 * TokenStore 白名单，实现“注销立即失效”。错误提示统一为“用户名或密码错误”，
 * 不暴露账号是否存在。</p>
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int MAX_FAIL_COUNT = 5;
    private static final int LOCK_MINUTES = 15;

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final TokenStore tokenStore;
    private final LoginLogService loginLogService;
    private final SysMenuService menuService;

    @Transactional
    public LoginVO login(LoginDTO dto) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername())
                .last("LIMIT 1"));
        if (user == null) {
            loginLogService.record(dto.getUsername(), false, "用户不存在");
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            loginLogService.record(dto.getUsername(), false, "账号已停用");
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }
        LocalDateTime now = LocalDateTime.now();
        if (user.getLockUntil() != null && user.getLockUntil().isAfter(now)) {
            loginLogService.record(dto.getUsername(), false, "账号已锁定");
            throw new BizException(ErrorCode.ACCOUNT_LOCKED);
        }
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            recordFailure(user, now);
            loginLogService.record(dto.getUsername(), false, "密码错误");
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }

        List<String> roles = userMapper.selectRoleCodes(user.getId());
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRealName(),
                user.getUserType(), roles, null);
        String token = tokenProvider.createToken(loginUser);
        tokenStore.save(user.getId(), token, tokenProvider.getExpireSeconds());

        user.setLoginFailCount(0);
        user.setLockUntil(null);
        user.setLastLoginTime(now);
        userMapper.updateById(user);

        LoginVO vo = toVO(user, roles);
        vo.setToken(token);
        vo.setExpireSeconds(tokenProvider.getExpireSeconds());
        loginLogService.record(user.getUsername(), true, "登录成功");
        return vo;
    }

    /** 当前登录人的动态菜单树。 */
    public List<SystemVos.MenuVO> menus() {
        return menuService.currentMenus();
    }

    /** 当前登录人信息，不回传 token */
    public LoginVO current() {
        LoginUser user = SecurityUtils.getLoginUser();
        LoginVO vo = new LoginVO();
        vo.setUserId(user.getUserId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setUserType(user.getUserType());
        vo.setRoles(user.getRoles());
        return vo;
    }

    public void logout() {
        tokenStore.remove(SecurityUtils.getUserId());
    }

    /**
     * 修改当前登录人密码。
     *
     * <p>安全策略：先校验旧密码，再 BCrypt 重新加密；成功后删除当前 token，
     * 强制重新登录，避免旧 token 继续使用。</p>
     */
    @Transactional
    public void changePassword(PasswordChangeDTO dto) {
        Long userId = SecurityUtils.getUserId();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.OLD_PASSWORD_INCORRECT);
        }
        if (passwordEncoder.matches(dto.getNewPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "新密码不能与旧密码相同");
        }
        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        user.setPwdUpdateTime(LocalDateTime.now());
        userMapper.updateById(user);
        tokenStore.remove(userId);
    }

    private void recordFailure(SysUser user, LocalDateTime now) {
        int fail = user.getLoginFailCount() == null ? 0 : user.getLoginFailCount();
        fail++;
        user.setLoginFailCount(fail);
        if (fail >= MAX_FAIL_COUNT) {
            user.setLockUntil(now.plusMinutes(LOCK_MINUTES));
        }
        userMapper.updateById(user);
    }

    private LoginVO toVO(SysUser user, List<String> roles) {
        LoginVO vo = new LoginVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setUserType(user.getUserType());
        vo.setRoles(roles);
        return vo;
    }
}