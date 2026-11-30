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
    COURSE_PLAN_NOT_FOUND(40407, "开课计划不存在"),
    TEACH_CLASS_NOT_FOUND(40408, "教学班不存在"),
    SCHEDULE_NOT_FOUND(40409, "排课记录不存在"),
    ADJUST_APPLY_NOT_FOUND(40410, "调停课申请不存在"),
    CLASSROOM_BORROW_NOT_FOUND(40411, "教室借用申请不存在"),
    COURSE_NOT_FOUND(40412, "课程不存在"),
    DEPT_NOT_FOUND(40413, "院系不存在"),
    ROUND_NOT_FOUND(40414, "选课轮次不存在"),
    RETAKE_APPLY_NOT_FOUND(40415, "重修申请不存在"),
    FEE_BILL_NOT_FOUND(40416, "账单不存在"),
    TEXTBOOK_ORDER_NOT_FOUND(40417, "教材订单不存在"),
    SELECTION_NOT_FOUND(40418, "选课记录不存在"),
    GRADE_RECORD_NOT_FOUND(40419, "成绩记录不存在"),
    GRADE_BATCH_NOT_FOUND(40420, "成绩提交批次不存在"),
    GRADE_CHANGE_NOT_FOUND(40421, "成绩修改申请不存在"),
    EVAL_TASK_NOT_FOUND(40422, "评教任务不存在"),
    EVAL_TASK_CLASS_NOT_FOUND(40423, "评教任务教学班不存在"),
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
    PLAN_HAS_CLASS(42243, "开课计划已产生教学班或选课记录，不能取消"),
    CLASS_HAS_SELECTION(42244, "教学班已有选课记录，不能删除或缩容"),
    CLASS_NO_MAIN_TEACHER(42245, "教学班至少需要一名主讲教师"),
    CLASS_SCOPE_REQUIRED(42246, "教学班至少需要一条授课范围"),
    SCHEDULE_STATUS(42247, "排课状态不允许该操作"),
    ROOM_CAPACITY(42248, "教室容量不足"),
    ROOM_TYPE(42249, "教室类型与课程类型不匹配"),
    WEEK_RANGE(42250, "教学周范围不合法"),
    ADJUST_DUPLICATE(42251, "该排课已有待审批的调课申请"),
    ADJUST_STATUS(42252, "调课申请状态不允许该操作"),
    BORROW_CONFLICT(42253, "教室借用时间与其他安排冲突"),
    BORROW_DATE(42254, "借用日期不在学期教学周范围内"),
    PUBLISH_FORBIDDEN(42255, "当前学期已有选课数据，不能撤回发布"),
    TEACHER_COURSE_NOT_ALLOWED(42256, "教师不具备该课程任课资格"),
    BIZ_RULE(42257, "业务规则校验失败"),
    ROUND_STATUS(42260, "选课轮次状态不允许该操作"),
    ROUND_WINDOW(42261, "当前不在选课时间内"),
    SELECTION_CREDIT_MAX(42262, "学期修读学分超过上限"),
    SELECTION_CREDIT_MIN(42263, "学期修读学分低于下限"),
    SELECTION_PREREQUISITE(42264, "先修课程未通过"),
    SELECTION_TIME_CONFLICT(42265, "与已选课程上课时间冲突"),
    SELECTION_REQUIRED_FIRST(42266, "请先完成必修课选课"),
    SELECTION_PAYMENT(42267, "存在未缴学费，暂不能选课"),
    SELECTION_WITHDRAW_EXPIRED(42268, "已超过退选申请时间"),
    SELECTION_SUBSTITUTION(42269, "课程类别不满足替代规则"),
    RETAKE_ELIGIBLE(42270, "不具备重修/刷分资格"),
    LOTTERY_STATUS(42271, "抽签状态不允许该操作"),
    SELECTION_SCOPE(42272, "不在该选课轮次适用范围内"),
    THEORY_LAB_NOT_BUNDLED(42273, "理论课与配套实验须同时选择"),
    RETAKE_PAYMENT(42274, "重修费未缴纳，资格已取消"),
    TEXTBOOK_NOT_AVAILABLE(42275, "该教学班未指定此教材"),
    SELECTION_STATUS(42276, "选课状态不允许该操作"),
    GRADE_WEIGHT_INVALID(42277, "考核方案权重合计必须为100%"),
    GRADE_COMPONENT_MISSING(42278, "存在未录入的必填成绩分项"),
    GRADE_STATUS_INVALID(42279, "成绩状态不允许该操作"),
    GRADE_NOT_OWNER(42280, "只能操作本人任课教学班的成绩"),
    GRADE_BATCH_STATUS(42281, "成绩提交批次状态不允许该操作"),
    GRADE_CHANGE_DUPLICATE(42282, "该成绩已有未办结的修改申请"),
    GRADE_SOURCE_INVALID(42283, "成绩来源或原始记录不合法"),
    SCORE_MODE_INVALID(42284, "成绩记录方式不合法"),
    EVAL_WINDOW(42285, "当前不在评教时间内"),
    EVAL_DUPLICATE(42286, "该教学班已提交过评教"),
    EVAL_SCOPE(42287, "不在评教范围内"),
    EVAL_QUESTION_REQUIRED(42288, "评教题目或必答项不合法"),
    TRANSCRIPT_EMPTY(42289, "暂无可导出的成绩"),
    GRADE_PUBLISH_EMPTY(42290, "教学班没有可发布的成绩"),
    GRADE_CHANGE_AUDIT_LEVEL(42291, "成绩修改申请的审核级别或状态不允许"),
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