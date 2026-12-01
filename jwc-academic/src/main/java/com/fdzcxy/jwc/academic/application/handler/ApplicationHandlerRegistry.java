package com.fdzcxy.jwc.academic.application.handler;

import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 十类申请 handler 注册表。
 *
 * <p>类型必须唯一；工作流引擎只按 business_type 查找 handler，不直接依赖具体申请类型。</p>
 */
@Component
public class ApplicationHandlerRegistry {

    private final Map<String, ApplicationHandler<?>> handlers = new LinkedHashMap<>();

    public ApplicationHandlerRegistry(List<ApplicationHandler<?>> handlerList) {
        for (ApplicationHandler<?> handler : handlerList) {
            ApplicationHandler<?> old = handlers.put(handler.type(), handler);
            if (old != null) {
                throw new IllegalStateException("重复的申请类型: " + handler.type());
            }
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends com.fdzcxy.jwc.academic.application.entity.ApplicationForm>
    ApplicationHandler<T> require(String type) {
        ApplicationHandler<?> handler = handlers.get(type);
        if (handler == null) {
            throw new BizException(ErrorCode.BAD_REQUEST);
        }
        return (ApplicationHandler<T>) handler;
    }

    public Map<String, ApplicationHandler<?>> all() {
        return handlers;
    }
}