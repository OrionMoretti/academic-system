package com.fdzcxy.jwc.common.exception;

import com.fdzcxy.jwc.common.api.ErrorCode;
import lombok.Getter;

/**
 * 业务异常。Service 层只抛该异常，由全局异常处理器统一转 Result。
 * 禁止在 Controller 里 try-catch 后返回不同结构。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }
}