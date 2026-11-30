package com.fdzcxy.jwc.common.api;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 统一响应体。所有 Controller 必须返回该类型，禁止直接透出实体。
 *
 * @param <T> 业务数据类型
 */
@Data
public class Result<T> implements Serializable {

    /** 0 表示成功，其余见 ErrorCode */
    private int code;
    private String message;
    private T data;
    /** 链路 ID，便于日志排查；由过滤器写入 MDC 并回填 */
    private String traceId;
    /** 统一字符串时间，避免前端把 long 当时间戳解析 */
    private String timestamp;

    public static <T> Result<T> ok(T data) {
        return build(0, "success", data);
    }

    public static Result<Void> ok() {
        return build(0, "success", null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return build(code, message, null);
    }

    public static <T> Result<T> fail(ErrorCode errorCode) {
        return build(errorCode.getCode(), errorCode.getMessage(), null);
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return build(errorCode.getCode(), message, null);
    }

    private static <T> Result<T> build(int code, String message, T data) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMessage(message);
        result.setData(data);
        result.setTimestamp(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return result;
    }
}