package com.fdzcxy.jwc.framework.security;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token 白名单存储。
 *
 * <p>优先使用 Redis（key = {@code jwc:auth:token:{userId}}，value = 当前 token，
 * TTL 与 JWT 一致），这样应用重启后已登录用户仍然有效；Redis 不可用或关闭时
 * 自动降级为进程内 Map，保证单机演示环境可启动、可登录。降级只影响“多实例共享登录态”
 * 能力，不影响 JWT 验签与接口鉴权。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TokenStore {

    private static final String KEY_PREFIX = "jwc:auth:token:";

    private final RedisTokenClient redisTokenClient;
    private final RedisProperties redisProperties;

    /** Redis 探测失败后置为 false，后续请求走本地 Map，避免每个请求都等待连接超时。 */
    private final Map<String, LocalToken> localTokens = new ConcurrentHashMap<>();
    private volatile boolean redisReady = false;

    @PostConstruct
    public void init() {
        if (!redisProperties.isEnabled()) {
            log.info("TokenStore：jwc.redis.enabled=false，使用进程内存储");
            return;
        }
        redisReady = redisTokenClient.ping();
        if (redisReady) {
            log.info("TokenStore：已连接 Redis {}:{}，登录 token 将写入 Redis", redisProperties.getHost(), redisProperties.getPort());
        } else {
            log.warn("TokenStore：Redis {}:{} 不可用，降级为进程内存储", redisProperties.getHost(), redisProperties.getPort());
        }
    }

    public void save(Long userId, String token, long ttlSeconds) {
        String key = KEY_PREFIX + userId;
        if (redisReady) {
            try {
                redisTokenClient.setex(key, ttlSeconds, token);
                return;
            } catch (Exception ex) {
                redisReady = false;
                log.warn("写 Redis 失败，TokenStore 降级为进程内存储：{}", ex.getMessage());
            }
        }
        localTokens.put(key, new LocalToken(token, System.currentTimeMillis() + ttlSeconds * 1000));
    }

    public boolean isValid(Long userId, String token) {
        String key = KEY_PREFIX + userId;
        if (redisReady) {
            try {
                String cached = redisTokenClient.get(key);
                return cached != null && cached.equals(token);
            } catch (Exception ex) {
                redisReady = false;
                log.warn("读 Redis 失败，TokenStore 降级为进程内存储：{}", ex.getMessage());
            }
        }
        LocalToken local = localTokens.get(key);
        if (local == null || local.expireAt < System.currentTimeMillis()) {
            localTokens.remove(key);
            return false;
        }
        return token.equals(local.token);
    }

    public void remove(Long userId) {
        String key = KEY_PREFIX + userId;
        if (redisReady) {
            try {
                redisTokenClient.del(key);
            } catch (Exception ex) {
                log.warn("删除 Redis token 失败：{}", ex.getMessage());
            }
        }
        localTokens.remove(key);
    }

    private record LocalToken(String token, long expireAt) {
    }
}