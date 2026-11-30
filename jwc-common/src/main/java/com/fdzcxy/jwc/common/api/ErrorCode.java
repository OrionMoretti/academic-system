package com.fdzcxy.jwc.common.api;

/**
 * 业务错误码。
 * 分段约定：
 * 400xx 参数/请求错误；401xx 认证；403xx 权限；404xx 资源不存在；
 * 409xx 并发/状态冲突；422xx 业务规则；500xx 系统错误。
 */
public enum ErrorCode {

    SUCCESS(0, "success"),
    BAD_REQUEST(40001, "请求参数不合法"),
    UNAUTHORIZED(40101, "未登录或登录已过期"),
    LOGIN_FAILED(40102, "用户名或密码错误"),
    ACCOUNT_DISABLED(40103, "账号已停用"),
    ACCOUNT_LOCKED(40104, "账号已锁定，请稍后再试"),
    FORBIDDEN(40301, "无权限访问"),
    NOT_FOUND(40401, "资源不存在"),
    STUDENT_NOT_FOUND(40402, "学生档案不存在"),
    TEACHER_NOT_FOUND(40403, "教师档案不存在"),
    PROGRAM_NOT_FOUND(40404, "培养方案不存在"),
    TERM_NOT_FOUND(40405, "学期不存在"),
    PLAN_COURSE_NOT_FOUND(40406, "方案课程不存在"),
    CONFLICT(40901, "数据已被修改，请刷新后重试"),
    DUPLICATE(40902, "数据已存在"),
    RULE_CONFIG_MISSING(42201, "规则参数缺失"),
    CREDIT_LIMIT(42202, "学分超出限制"),
    PREREQUISITE(42203, "先修课程未通过"),
    NOT_PAID(42204, "存在未缴费记录"),
    SCHEDULE_CONFLICT(42205, "上课时间冲突"),
    GPA_NOT_ENOUGH(42206, "GPA 未达到要求"),
    PLAN_STATUS(42230, "培养方案状态不允许该操作"),
    CREDIT_STEP(42231, "学分必须是 0.5 的整数倍"),
    REQUIREMENT_SUM(42232, "分类要求学分合计与方案总学分不一致"),
    PREREQUISITE_CYCLE(42233, "先修课程存在循环依赖"),
    PREREQUISITE_TERM(42234, "先修课程学期必须早于后续课程"),
    THEORY_LAB_BUNDLE(42235, "理论课与实验课必须同方案同学期"),
    DATA_REFERENCED(42236, "数据已被引用，不能删除，只能停用"),
    CREDIT_MISMATCH(42237, "学分或课程属性与课程库不一致"),
    TEACHER_ACCOUNT(42238, "教师账号创建失败"),
    TERM_DISABLED(42239, "学期已停用，不能设为当前学期"),
    CALENDAR_RANGE(42240, "校历日期不在学期范围内"),
    PLAN_NOT_DRAFT(42241, "只有草稿状态的方案可以编辑"),
    CATEGORY_NOT_LEAF(42242, "只能挂到末级课程类别"),
    INTERNAL_ERROR(50001, "系统繁忙，请稍后重试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}