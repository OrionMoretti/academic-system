package com.fdzcxy.jwc.academic.application.handler;

import com.fdzcxy.jwc.academic.application.entity.ApplicationForm;

import java.util.Map;

/**
 * 十类申请单的业务处理器。
 *
 * <p>工作流引擎只依赖 ApplicationForm 公共字段；具体表字段、资格校验和审批通过后的
 * 业务副作用由各 handler 负责，新增申请类型时只需新增一个 handler。</p>
 */
public interface ApplicationHandler<T extends ApplicationForm> {

    /** 业务类型，对应 /api/applications/{type}。 */
    String type();

    /** 中文名。 */
    String displayName();

    /** 数据库表名。 */
    String tableName();

    /** 提交 DTO 类型。 */
    Class<?> dtoClass();

    /** 创建一条 PENDING 申请并返回主键。 */
    Long create(Object dto, Map<String, Object> student);

    /** 创建空实体。 */
    T newForm();

    /** 按主键读取业务单。 */
    T getForm(Long id);

    /** 把 DTO 和当前学生信息写入实体。 */
    void fill(T form, Object dto, Map<String, Object> student);

    /** 列表/详情补充展示字段。 */
    default void enrich(Map<String, Object> row) {
    }

    /** 审批通过后的业务副作用，必须幂等。 */
    default void onApproved(T form) {
    }

    /** 驳回后的业务副作用。 */
    default void onRejected(T form) {
    }

    /** 撤回后的业务副作用。 */
    default void onWithdrawn(T form) {
    }
}