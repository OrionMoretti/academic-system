package com.fdzcxy.jwc.framework.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置。secret 至少 32 字节，生产环境必须通过环境变量覆盖。
 */
@Data
@Component
@ConfigurationProperties(prefix = "jwc.jwt")
public class JwtProperties {

    /** 签名密钥，默认值仅用于本地开发 */
    private String secret = "jwc-local-dev-secret-change-me-2026-please-32bytes";

    /** 过期秒数，默认 8 小时 */
    private long expireSeconds = 28800L;

    /** 签发者 */
    private String issuer = "jwc";
}