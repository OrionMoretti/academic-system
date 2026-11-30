package com.fdzcxy.jwc.framework.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 演示环境 Redis 连接配置。
 *
 * <p>课程设计不额外引入 Redis 客户端依赖，这里使用 JDK Socket 实现最小 RESP 协议客户端，
 * 只覆盖 Token 白名单需要的 SETEX / GET / DEL / PING；生产项目应替换为
 * spring-boot-starter-data-redis + Lettuce 连接池。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "jwc.redis")
public class RedisProperties {

    /** 是否启用 Redis；关闭时 TokenStore 直接使用进程内 Map。 */
    private boolean enabled = true;

    /** Redis 主机，WSL2 安装的 Redis 通过 localhost 转发到 Windows。 */
    private String host = "127.0.0.1";

    /** Redis 端口。 */
    private int port = 6379;

    /** 建连与读写超时，单位毫秒；超时后降级到进程内 Map，避免登录被 Redis 故障拖死。 */
    private int timeoutMillis = 800;

    /** Redis 密码，本地默认为空。 */
    private String password = "";

    /** Redis 逻辑库。 */
    private int database = 0;
}