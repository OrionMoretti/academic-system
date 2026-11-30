package com.fdzcxy.jwc.framework.security;

import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * JWT 签发与解析。
 * 只做“身份声明”，权限由 SecurityContext 中的 LoginUser 提供；
 * 服务端会话状态由 TokenStore（Redis 白名单）维护，支持注销立即失效。
 */
@Component
public class JwtTokenProvider {

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtTokenProvider(JwtProperties properties) {
        this.properties = properties;
        byte[] bytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("jwc.jwt.secret 至少需要 32 字节");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String createToken(LoginUser user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + properties.getExpireSeconds() * 1000);
        return Jwts.builder()
                .issuer(properties.getIssuer())
                .subject(String.valueOf(user.getUserId()))
                .claim("username", user.getUsername())
                .claim("realName", user.getRealName())
                .claim("userType", user.getUserType())
                .claim("roles", user.getRoles())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(properties.getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** 从 token 构造轻量登录用户；签名/过期校验由 parse 完成 */
    @SuppressWarnings("unchecked")
    public LoginUser toLoginUser(Claims claims, String token) {
        LoginUser user = new LoginUser();
        user.setUserId(Long.valueOf(claims.getSubject()));
        user.setUsername(claims.get("username", String.class));
        user.setRealName(claims.get("realName", String.class));
        user.setUserType(claims.get("userType", String.class));
        Object roles = claims.get("roles");
        if (roles instanceof List<?> list) {
            user.setRoles(list.stream().map(String::valueOf).toList());
        } else {
            user.setRoles(List.of());
        }
        user.setToken(token);
        return user;
    }

    public long getExpireSeconds() {
        return properties.getExpireSeconds();
    }

    public Map<String, Object> describe(LoginUser user) {
        return Map.of("userId", user.getUserId(), "username", user.getUsername());
    }

    public BizException unauthorized() {
        return new BizException(ErrorCode.UNAUTHORIZED);
    }
}