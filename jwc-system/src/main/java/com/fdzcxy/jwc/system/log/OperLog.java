package com.fdzcxy.jwc.system.log;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解。标注在系统管理的写操作 Controller 方法上。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperLog {

    /** 操作标题，例如“新增用户”。 */
    String title();

    /** 业务类型，便于检索：INSERT/UPDATE/DELETE/GRANT/OTHER。 */
    String businessType() default "OTHER";
}
