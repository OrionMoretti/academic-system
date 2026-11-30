package com.fdzcxy.jwc.framework.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * 最小 Redis RESP 客户端。
 *
 * <p>只实现 Token 白名单用到的 PING / SETEX / GET / DEL，避免为一个功能引入完整
 * Redis 客户端依赖；每次命令使用短连接，超时后由 TokenStore 降级。
 * 这是演示环境的轻量实现，生产应换成 Lettuce 连接池。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisTokenClient {

    private final RedisProperties properties;

    /** 探测 Redis 是否可用；连接失败不抛异常，由 TokenStore 决定降级。 */
    public boolean ping() {
        try {
            String pong = execute("PING");
            return "PONG".equalsIgnoreCase(pong);
        } catch (Exception ex) {
            log.warn("Redis 不可用，TokenStore 将降级为进程内存储：{}", ex.getMessage());
            return false;
        }
    }

    /** SETEX key ttl value。 */
    public void setex(String key, long ttlSeconds, String value) throws IOException {
        execute("SETEX", key, String.valueOf(ttlSeconds), value);
    }

    /** GET key；key 不存在返回 null。 */
    public String get(String key) throws IOException {
        return execute("GET", key);
    }

    /** DEL key。 */
    public void del(String key) throws IOException {
        execute("DEL", key);
    }

    /**
     * 执行任意 RESP 命令（模块 4 选课余量 Lua 预扣使用）。
     * 只供框架内轻量场景使用，不应在业务代码中拼接用户输入。
     */
    public String command(String... args) throws IOException {
        return execute(args);
    }

    private String execute(String... command) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(properties.getHost(), properties.getPort()),
                    properties.getTimeoutMillis());
            socket.setSoTimeout(properties.getTimeoutMillis());
            InputStream in = socket.getInputStream();
            OutputStream out = socket.getOutputStream();

            if (properties.getPassword() != null && !properties.getPassword().isBlank()) {
                writeCommand(out, "AUTH", properties.getPassword());
                readResponse(in);
            }
            if (properties.getDatabase() > 0) {
                writeCommand(out, "SELECT", String.valueOf(properties.getDatabase()));
                readResponse(in);
            }

            writeCommand(out, command);
            return readResponse(in);
        }
    }

    private void writeCommand(OutputStream out, String... args) throws IOException {
        StringBuilder builder = new StringBuilder();
        builder.append('*').append(args.length).append("\r\n");
        for (String arg : args) {
            byte[] bytes = arg.getBytes(StandardCharsets.UTF_8);
            builder.append('$').append(bytes.length).append("\r\n").append(arg).append("\r\n");
        }
        out.write(builder.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private String readResponse(InputStream in) throws IOException {
        int type = in.read();
        if (type < 0) {
            throw new IOException("Redis 连接被关闭");
        }
        return switch (type) {
            case '+' -> readLine(in);
            case '-' -> throw new IOException("Redis 返回错误：" + readLine(in));
            case ':' -> readLine(in);
            case '$' -> readBulkString(in);
            default -> throw new IOException("无法识别的 Redis 响应类型：" + (char) type);
        };
    }

    private String readBulkString(InputStream in) throws IOException {
        String lengthText = readLine(in);
        int length = Integer.parseInt(lengthText);
        if (length < 0) {
            return null;
        }
        byte[] data = in.readNBytes(length);
        // 消费 bulk string 末尾的 CRLF
        in.read();
        in.read();
        return new String(data, StandardCharsets.UTF_8);
    }

    private String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int current;
        while ((current = in.read()) != -1) {
            if (current == '\r') {
                int next = in.read();
                if (next == '\n') {
                    break;
                }
                buffer.write(current);
                if (next != -1) {
                    buffer.write(next);
                }
            } else {
                buffer.write(current);
            }
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }
}