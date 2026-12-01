package com.fdzcxy.jwc.system.controller;

import com.fdzcxy.jwc.common.api.Result;
import com.fdzcxy.jwc.system.dto.LoginDTO;
import com.fdzcxy.jwc.system.dto.PasswordChangeDTO;
import com.fdzcxy.jwc.system.service.AuthService;
import com.fdzcxy.jwc.system.vo.LoginVO;
import com.fdzcxy.jwc.system.vo.SystemVos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。除 login 外均要求 Bearer token。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.ok(authService.login(dto));
    }

    @GetMapping("/me")
    public Result<LoginVO> me() {
        return Result.ok(authService.current());
    }

    /** 当前登录人可见菜单树，前端据此生成动态路由。 */
    @GetMapping("/menus")
    public Result<java.util.List<SystemVos.MenuVO>> menus() {
        return Result.ok(authService.menus());
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok();
    }

    /** 修改当前登录人密码；成功后旧 token 失效，需重新登录。 */
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordChangeDTO dto) {
        authService.changePassword(dto);
        return Result.ok();
    }
}