package com.fdzcxy.jwc.system.service;

import com.fdzcxy.jwc.system.entity.SysLoginLog;
import com.fdzcxy.jwc.system.mapper.SysLoginLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

/**
 * 登录日志。
 *
 * <p>用 REQUIRES_NEW 独立事务：登录失败时 AuthService 会抛业务异常回滚，
 * 但日志必须保留，否则无法审计暴力破解。日志写入失败不能影响登录主流程。</p>
 */
@Service
@RequiredArgsConstructor
public class LoginLogService {

    private final SysLoginLogMapper loginLogMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String username, boolean success, String message) {
        try {
            HttpServletRequest request = currentRequest();
            SysLoginLog log = new SysLoginLog();
            log.setUsername(username == null ? "" : username);
            log.setIp(request == null ? null : clientIp(request));
            log.setBrowser(request == null ? null : browser(request.getHeader("User-Agent")));
            log.setOs(request == null ? null : os(request.getHeader("User-Agent")));
            log.setStatus(success ? 1 : 0);
            log.setMsg(truncate(message, 250));
            log.setLoginTime(LocalDateTime.now());
            loginLogMapper.insert(log);
        } catch (Exception ignored) {
            // 审计日志写入失败不得影响认证主流程
        }
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }

    private String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isBlank()) {
            ip = request.getRemoteAddr();
        }
        int comma = ip.indexOf(',');
        return truncate(comma > 0 ? ip.substring(0, comma).trim() : ip, 60);
    }

    private String browser(String ua) {
        if (ua == null) {
            return "Unknown";
        }
        String s = ua.toLowerCase();
        if (s.contains("edg/")) return "Edge";
        if (s.contains("chrome/")) return "Chrome";
        if (s.contains("firefox/")) return "Firefox";
        if (s.contains("safari/")) return "Safari";
        if (s.contains("msie") || s.contains("trident")) return "IE";
        return "Other";
    }

    private String os(String ua) {
        if (ua == null) {
            return "Unknown";
        }
        String s = ua.toLowerCase();
        if (s.contains("windows")) return "Windows";
        if (s.contains("android")) return "Android";
        if (s.contains("iphone") || s.contains("ipad")) return "iOS";
        if (s.contains("mac os")) return "macOS";
        if (s.contains("linux")) return "Linux";
        return "Other";
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
