package com.fdzcxy.jwc.framework.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token 白名单存储。
 *
 * <p>课程设计演示环境未提供可用的 Redis 服务与客户端依赖，本实现使用进程内 Map，
 * 保证单机启动即可运行；接口语义与 Redis 版一致（key = jwc:auth:token:{userId}，
 * value = 当前 token，TTL 与 JWT 一致）。生产部署时只需将本类替换为
 * StringRedisTemplate 实现，不需要改动调用方。</p>
 */
@Slf4j
@Component
public class TokenStore {

    private static final String KEY_PREFIX = "jwc:auth:token:";

    private final Map<String, LocalToken> tokens = new ConcurrentHashMap<>();

    public void save(Long userId, String token, long ttlSeconds) {
        tokens.put(KEY_PREFIX + userId, new LocalToken(token, System.currentTimeMillis() + ttlSeconds * 1000));
    }

    public boolean isValid(Long userId, String token) {
        String key = KEY_PREFIX + userId;
        LocalToken local = tokens.get(key);
        if (local == null || local.expireAt < System.currentTimeMillis()) {
            tokens.remove(key);
            return false;
        }
        return token.equals(local.token);
    }

    public void remove(Long userId) {
        tokens.remove(KEY_PREFIX + userId);
    }

    private record LocalToken(String token, long expireAt) {
    }
}