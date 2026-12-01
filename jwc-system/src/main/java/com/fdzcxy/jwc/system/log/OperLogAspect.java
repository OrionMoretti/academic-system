package com.fdzcxy.jwc.system.log;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import com.fdzcxy.jwc.system.entity.SysOperLog;
import com.fdzcxy.jwc.system.mapper.SysOperLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.Arrays;

/**
 * 操作日志切面。
 *
 * <p>参数和结果都截断 2000 字符，密码/旧密码/新密码/token 字段脱敏；
 * 写日志失败只打印告警，不影响业务。</p>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperLogAspect {

    private static final int MAX_TEXT = 2000;

    private final SysOperLogMapper operLogMapper;
    private final ObjectMapper objectMapper;

    @Around("@annotation(operLog)")
    public Object around(ProceedingJoinPoint pjp, OperLog operLog) throws Throwable {
        long start = System.currentTimeMillis();
        Object result = null;
        Throwable error = null;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable e) {
            error = e;
            throw e;
        } finally {
            save(pjp, operLog, result, error, System.currentTimeMillis() - start);
        }
    }

    private void save(ProceedingJoinPoint pjp, OperLog annotation, Object result,
                      Throwable error, long cost) {
        try {
            HttpServletRequest request = currentRequest();
            SysOperLog log = new SysOperLog();
            log.setTitle(annotation.title());
            log.setBusinessType(annotation.businessType());
            log.setMethod(pjp.getSignature().toShortString());
            log.setRequestMethod(request == null ? null : request.getMethod());
            log.setOperUrl(request == null ? null : request.getRequestURI());
            log.setOperIp(request == null ? null : clientIp(request));
            LoginUser user = SecurityUtils.getLoginUserOrNull();
            if (user != null) {
                log.setOperUserId(user.getUserId());
                log.setOperName(user.getRealName());
            }
            log.setOperParam(scrub(writeArgs(pjp.getArgs())));
            log.setJsonResult(result == null ? null : scrub(write(result)));
            log.setStatus(error == null ? 1 : 0);
            log.setErrorMsg(error == null ? null : truncate(error.getMessage(), MAX_TEXT));
            log.setCostTime(cost);
            log.setOperTime(LocalDateTime.now());
            operLogMapper.insert(log);
        } catch (Exception e) {
            log.warn("写入操作日志失败: {}", e.getMessage());
        }
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }

    private String writeArgs(Object[] args) {
        try {
            Object[] safe = Arrays.stream(args)
                    .filter(a -> !(a instanceof jakarta.servlet.ServletRequest)
                            && !(a instanceof jakarta.servlet.ServletResponse))
                    .toArray();
            return objectMapper.writeValueAsString(safe);
        } catch (Exception e) {
            return null;
        }
    }

    private String write(Object result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            return null;
        }
    }

    private String scrub(String text) {
        if (text == null) return null;
        String masked = text.replaceAll(
                "(?i)(\"(?:password|oldPassword|newPassword|token)\"\\s*:\\s*\")[^\"]*(\")",
                "$1******$2");
        return truncate(masked, MAX_TEXT);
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

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
