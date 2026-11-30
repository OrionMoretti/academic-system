# -*- coding: utf-8 -*-
"""生成教务系统初始化与演示数据 SQL。

用法（在项目根目录）：
    py tools/gen_seed.py
产物：
    sql/02_data.sql          系统/基础数据/培养方案/规则参数
    sql/03_demo_business.sql 教学班/选课/成绩/课表/预警

口径：软件工程专业 2022 级 2 个班共 60 人；2022-2023-1 至 2025-2026-2 共 8 个学期，
当前学期 2025-2026-1；总学分 165，院选 8 学分；账号密码统一 123456（BCrypt 密文）。

两个 SQL 均可重复执行：开头 USE jwc; SET NAMES utf8mb4; 然后按依赖反序 DELETE 再 INSERT；
不显式写入生成列（active_flag / selected_flag / create_time 等由数据库默认值处理）。
"""
import os
import random
import datetime

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT02 = os.path.join(ROOT, 'sql', '02_data.sql')
OUT03 = os.path.join(ROOT, 'sql', '03_demo_business.sql')

PWD_HASH = '$2b$10$k1NJIBM2cLIOCfaEPbVKB.lXBMKrt0BikqRWLq1kNU4QSdhQUIoiC'
SEED = 20221130
CUR_TERM = 7          # 2025-2026-1
TOTAL_CREDIT = 165.0

# ---------------------------------------------------------------------------
# 通用工具
# ---------------------------------------------------------------------------

def qv(v):
    """SQL 值字面量。"""
    if v is None:
        return 'NULL'
    if isinstance(v, bool):
        return '1' if v else '0'
    if isinstance(v, (int, float)):
        return str(v)
    s = str(v)
    return "'" + s.replace('\\', '\\\\').replace("'", "''") + "'"


def insert_stmt(table, cols, rows, chunk=200):
    """生成一条或多条显式列名的 INSERT。"""
    out = []
    for i in range(0, len(rows), chunk):
        part = rows[i:i + chunk]
        vals = ',\n  '.join('(' + ', '.join(qv(x) for x in r) + ')' for r in part)
        out.append('INSERT INTO `%s` (%s) VALUES\n  %s;' % (table, ', '.join('`%s`' % c for c in cols), vals))
    return out


def dec1(x):
    return '%.1f' % float(x)


def dec2(x):
    return '%.2f' % float(x)


def dec4(x):
    return '%.4f' % float(x)


def header(title):
    bar = '-- ' + '=' * 74
    return [bar, '-- ' + title, bar]


def section(title):
    return ['', '-- ' + '-' * 70, '-- ' + title, '-- ' + '-' * 70]


# ---------------------------------------------------------------------------
# 基础字典数据
# ---------------------------------------------------------------------------

# 院系：1 信息工程系 / 2 软件工程教研室 / 3 教务部 / 4 经济管理系
DEPTS = [
    (1, 0, '0', 'CS', '信息工程系', 'COLLEGE', '王建华', '0591-22861001', 'cs@example.edu.cn', 1, 1, '软件工程、计算机科学与技术专业所在院系'),
    (2, 1, '0,1', 'SE', '软件工程教研室', 'DEPARTMENT', '李建国', '0591-22861002', 'se@example.edu.cn', 1, 1, '软件工程专业教研室'),
    (3, 0, '0', 'JWC', '教务部', 'ADMIN', '陈志强', '0591-22861003', 'jwc@example.edu.cn', 2, 1, '教务管理职能部门'),
    (4, 0, '0', 'EM', '经济管理系', 'COLLEGE', '赵晓梅', '0591-22861004', 'em@example.edu.cn', 3, 1, '工商管理专业所在院系'),
]

# 角色：id, code, name, data_scope, builtin, sort, remark
ROLES = [
    (1, 'SUPER_ADMIN', '超级管理员', 'ALL', 1, 1, '系统内置，拥有全部权限'),
    (2, 'ACADEMIC_ADMIN', '教务管理员', 'ALL', 1, 2, '教务部管理员，负责教学运行'),
    (3, 'DEPT_SECRETARY', '系部教学秘书', 'DEPT', 1, 3, '系部教学秘书，负责本系数据'),
    (4, 'TEACHER', '教师', 'SELF', 1, 4, '任课教师'),
    (5, 'STUDENT', '学生', 'SELF', 1, 5, '在籍学生'),
]

# 菜单：id, parent, name, type, path, component, perm, icon, sort, visible, keep_alive, status
MENUS = [
    (1, 0, '个人中心', 'DIR', '/portal', 'Layout', None, 'User', 1, 1, 0, 1),
    (2, 1, '个人信息', 'MENU', 'profile', 'portal/profile/Index', 'portal:profile:view', 'Profile', 1, 1, 1, 1),
    (3, 2, '修改联系方式', 'BUTTON', None, None, 'portal:profile:edit', None, 1, 0, 0, 1),
    (4, 1, '培养计划', 'MENU', 'program', 'portal/program/Index', 'portal:program:view', 'Reading', 2, 1, 1, 1),
    (5, 1, '学分账本', 'MENU', 'credit-ledger', 'portal/credit/Ledger', 'portal:ledger:view', 'Wallet', 3, 1, 1, 1),
    (6, 1, '学业进度', 'MENU', 'progress', 'portal/progress/Index', 'portal:progress:view', 'TrendCharts', 4, 1, 1, 1),
    (7, 1, '教师任课', 'MENU', 'teacher/profile', 'portal/teacher/Index', 'portal:teacher:view', 'School', 5, 1, 1, 1),
    (8, 0, '系统管理', 'DIR', '/admin', 'Layout', None, 'Setting', 2, 1, 0, 1),
    (9, 8, '用户管理', 'MENU', 'user', 'system/user/index', 'system:user:list', 'UserFilled', 1, 1, 1, 1),
    (10, 8, '角色管理', 'MENU', 'role', 'system/role/index', 'system:role:list', 'Avatar', 2, 1, 1, 1),
    (11, 8, '菜单管理', 'MENU', 'menu', 'system/menu/index', 'system:menu:list', 'Menu', 3, 1, 1, 1),
    (12, 8, '规则参数', 'MENU', 'rule', 'system/rule/index', 'system:rule:list', 'Tools', 4, 1, 1, 1),
]

ROLE_MENUS = {
    1: [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12],
    2: [1, 2, 3, 8, 9, 10, 11, 12],
    3: [1, 2, 3, 4, 5, 6, 8, 9],
    4: [1, 2, 3, 7],
    5: [1, 2, 3, 4, 5, 6],
}

DICTS = [
    ('student_status', '学籍状态', [
        ('ENROLLED', '在籍', 1), ('SUSPENDED', '休学', 2), ('RETAINED', '保留学籍', 3),
        ('ENLISTED', '入伍', 4), ('WITHDRAWN', '退学', 5), ('GRADUATED', '毕业', 6), ('COMPLETED', '结业', 7)]),
    ('study_form', '学习形式', [('FULL_TIME', '全日制', 1), ('PART_TIME', '非全日制', 2)]),
    ('user_type', '用户类型', [('ADMIN', '管理员', 1), ('TEACHER', '教师', 2), ('STUDENT', '学生', 3), ('OTHER', '其他', 4)]),
    ('teacher_type', '教师类型', [('FULL_TIME', '专任', 1), ('PART_TIME', '兼职', 2), ('EXTERNAL', '外聘', 3)]),
    ('score_mode', '成绩记录方式', [('HUNDRED', '百分制', 1), ('FIVE_LEVEL', '五级制', 2), ('TWO_LEVEL', '两级制', 3)]),
    ('assess_type', '考核方式', [('EXAM', '考试', 1), ('CHECK', '考查', 2)]),
    ('grade_record_status', '成绩记录状态', [
        ('DRAFT', '草稿', 1), ('SUBMITTED', '已提交', 2), ('DEPT_AUDITED', '系部已审核', 3),
        ('ACADEMIC_AUDITED', '教务已审核', 4), ('PUBLISHED', '已发布', 5), ('REJECTED', '已驳回', 6)]),
    ('enroll_selection_status', '选课记录状态', [
        ('SUBMITTED', '抽签志愿', 1), ('SELECTED', '已选中', 2), ('WAITLIST', '候补', 3),
        ('WITHDRAWN', '已退选', 4), ('INVALID', '未中签/失效', 5)]),
    ('warn_type', '预警类型', [('SCORE_WARNING', '成绩警告', 1), ('ACADEMIC_CRISIS', '学业危机警告', 2)]),
    ('warn_level', '预警级别', [('SEMESTER', '学期', 1), ('YEAR', '学年', 2), ('TWO_YEAR', '两学年', 3)]),
]

# 规则参数：(分组, 键, 中文名, 值, 类型, 单位, 说明)
RULES = [
    ('STUDY', 'study.standard_years.4y', '四年制标准学制', '4', 'INT', '年', '本科四年制标准修读年限'),
    ('STUDY', 'study.standard_years.5y', '五年制标准学制', '5', 'INT', '年', '五年制专业标准修读年限'),
    ('STUDY', 'study.standard_years.zhuan_sheng_ben', '专升本标准学制', '2', 'INT', '年', '专升本标准学制'),
    ('STUDY', 'study.max_extension.undergrad', '本科最长延长年限', '2', 'INT', '年', '最长学习年限=标准学制+2年'),
    ('STUDY', 'study.max_extension.zhuan_sheng_ben', '专升本最长延长年限', '1', 'INT', '年', ''),
    ('STUDY', 'study.max_extension.special', '特殊情况再延长期限', '1', 'INT', '年', '需审批'),
    ('STUDY', 'study.suspend.max_years.undergrad', '本科累计休学上限', '2', 'INT', '年', ''),
    ('STUDY', 'study.suspend.max_years.zhuan_sheng_ben', '专升本累计休学上限', '1', 'INT', '年', ''),
    ('STUDY', 'study.suspend.each_max_years', '每次休学上限', '1', 'INT', '年', ''),
    ('STUDY', 'study.enlistment.retain_years', '入伍退役后保留年限', '2', 'INT', '年', ''),
    ('STUDY', 'study.enlistment.exclude_duration', '服役期是否不计入年限', 'true', 'BOOLEAN', None, ''),
    ('CREDIT', 'credit.min_unit', '学分最小单位', '0.5', 'DECIMAL', '学分', '学分必须为 0.5 的倍数'),
    ('CREDIT', 'credit.theory.hours_per_credit', '理论课每学分学时', '16', 'INT', '学时', '理论 16 学时=1 学分'),
    ('CREDIT', 'credit.practice.hours_min', '集中实训每学分最少学时', '24', 'INT', '学时', ''),
    ('CREDIT', 'credit.practice.hours_max', '集中实训每学分最多学时', '32', 'INT', '学时', ''),
    ('CREDIT', 'credit.practice.week_per_credit', '集中实践每周学分', '1', 'INT', '学分/周', '1 周=1 学分'),
    ('CREDIT', 'graduation.credits.4y.engineering', '四年制理工类毕业学分', '165', 'DECIMAL', '学分', '软件工程专业适用'),
    ('CREDIT', 'graduation.credits.4y.economics_arts', '四年制经管艺类毕业学分', '160', 'DECIMAL', '学分', ''),
    ('CREDIT', 'graduation.credits.5y', '五年制毕业学分', '200', 'DECIMAL', '学分', ''),
    ('CREDIT', 'graduation.credits.zhuan_sheng_ben', '专升本毕业学分', '80', 'DECIMAL', '学分', ''),
    ('CREDIT', 'graduation.early.gpa', '提前毕业 GPA 门槛', '3.5', 'DECIMAL', None, '累计 GPA'),
    ('CREDIT', 'graduation.early.max_years', '提前毕业最多年限', '1', 'INT', '年', ''),
    ('CREDIT', 'graduation.discipline.clear_required', '毕业需处分解除', 'true', 'BOOLEAN', None, ''),
    ('CREDIT', 'graduation.completion.certificate_years', '结业换证期限', '1', 'INT', '年', ''),
    ('FEE', 'fee.unit_price.min.public_basic', '公共基础课最低学分单价', '282.00', 'DECIMAL', '元/学分', '取公式单价与 282 的较大值'),
    ('FEE', 'fee.retake.first_multiplier', '首次重修收费倍数', '0.50', 'DECIMAL', None, ''),
    ('FEE', 'fee.retake.repeat_multiplier', '再次重修收费倍数', '1.00', 'DECIMAL', None, ''),
    ('FEE', 'fee.retake.score_retake_multiplier', '刷分重修收费倍数', '1.00', 'DECIMAL', None, ''),
    ('FEE', 'fee.unit_price.scale', '学分单价保留位数', '2', 'INT', '位', ''),
    ('FEE', 'fee.rounding.mode', '金额舍入方式', 'HALF_UP', 'STRING', None, ''),
    ('SELECTION', 'selection.credits.max', '学期选课学分上限', '30', 'DECIMAL', '学分', '含重修'),
    ('SELECTION', 'selection.credits.min', '学期选课学分下限', '15', 'DECIMAL', '学分', '毕业学期豁免'),
    ('SELECTION', 'selection.credits.overload_approval', '超上限转审批', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.credits.underload_approval', '低于下限转审批', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.credits.graduation_term_exempt', '毕业学期豁免下限', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.withdraw.weeks', '退选窗口周数', '2', 'INT', '周', '开学 2 周内可退选'),
    ('SELECTION', 'selection.withdraw.approval', '退选是否走审批', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.payment.required', '未缴费不能选课', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.payment.cancel_pre_selected', '未缴费取消预选', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.required.first', '必修优先', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.required.auto_select', '必修自动预置', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.repeat.priority', '重修优先', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.repeat.reserve_seats', '重修预留座位', '0', 'INT', '个', '热门公共课按班覆盖'),
    ('SELECTION', 'selection.prerequisite.enforce', '先修关系校验', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.theory_lab.bundle', '理论+实验同选校验', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.schedule.conflict', '时间冲突校验', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.substitution.major_elective_to_public.max', '专业任选替代院选上限', '4', 'DECIMAL', '学分', ''),
    ('SELECTION', 'selection.lottery.max_choices', '抽签志愿上限', '5', 'INT', '个', ''),
    ('SELECTION', 'selection.lottery.waitlist_enabled', '启用候补', 'true', 'BOOLEAN', None, ''),
    ('SELECTION', 'selection.lottery.random_scale', '抽签随机号小数位', '10', 'INT', '位', ''),
    ('SELECTION', 'selection.seat.redis.ttl_seconds', '座位预扣过期秒数', '300', 'INT', '秒', ''),
    ('SELECTION', 'selection.seat.reconcile.cron', '座位对账任务 cron', '0 */5 * * * ?', 'STRING', None, ''),
    ('GRADE', 'grade.pass_score', '及格分数线', '60', 'DECIMAL', None, ''),
    ('GRADE', 'grade.weights.sum', '考核分项权重合计', '100', 'DECIMAL', '%', ''),
    ('GRADE', 'grade.component.required', '提交前校验分项完整', 'true', 'BOOLEAN', None, ''),
    ('GRADE', 'grade.score.integer', '百分制成绩取整', 'true', 'BOOLEAN', None, ''),
    ('GRADE', 'grade.absent.label', '旷考成绩标记', '旷考', 'STRING', None, ''),
    ('GPA', 'gpa.formula.divisor', '百分制绩点除数', '10', 'DECIMAL', None, '绩点=成绩/10-5'),
    ('GPA', 'gpa.formula.offset', '百分制绩点减数', '5', 'DECIMAL', None, ''),
    ('GPA', 'gpa.formula.scale', '绩点保留位数', '2', 'INT', '位', ''),
    ('GPA', 'gpa.min_counted', '绩点下限', '1', 'DECIMAL', None, '小于 1 按 0 计'),
    ('GPA', 'gpa.makeup.point', '补考及格绩点', '1', 'DECIMAL', None, ''),
    ('GPA', 'gpa.makeup.archive.factor', '补考档案成绩折算系数', '0.5', 'DECIMAL', None, '档案=(补考-60)*0.5+60'),
    ('GPA', 'gpa.two_level.counted', '两级制是否计入 GPA', 'false', 'BOOLEAN', None, '默认不计入分子分母'),
    ('GPA', 'gpa.level.excellent', '五级制优秀绩点', '4.5', 'DECIMAL', None, ''),
    ('GPA', 'gpa.level.good', '五级制良好绩点', '3.5', 'DECIMAL', None, ''),
    ('GPA', 'gpa.level.medium', '五级制中等绩点', '2.5', 'DECIMAL', None, ''),
    ('GPA', 'gpa.level.pass', '五级制及格绩点', '1.5', 'DECIMAL', None, ''),
    ('GPA', 'gpa.level.fail', '五级制不及格绩点', '0', 'DECIMAL', None, ''),
    ('GPA', 'gpa.retake.archive.best', '重修/刷分档案取最高', 'true', 'BOOLEAN', None, ''),
    ('EXAM', 'exam.makeup.previous_term_only', '补考仅限前一学期', 'true', 'BOOLEAN', None, ''),
    ('EXAM', 'exam.makeup.practice_allowed', '实践环节允许补考', 'false', 'BOOLEAN', None, ''),
    ('EXAM', 'exam.delay.apply_days_before', '缓考提前申请天数', '3', 'INT', '天', ''),
    ('EXAM', 'exam.delay.max_courses', '每学期缓考门数上限', '3', 'INT', '门', ''),
    ('EXAM', 'exam.delay.evidence_required', '缓考需附证明', 'true', 'BOOLEAN', None, ''),
    ('EXAM', 'exam.delay.makeup_same_room', '缓考与补考同场', 'true', 'BOOLEAN', None, ''),
    ('EXAM', 'exam.delay.fail_retake', '缓考不及格须重修', 'true', 'BOOLEAN', None, ''),
    ('EXAM', 'exam.absent.late_minutes', '迟到记旷考分钟数', '30', 'INT', '分钟', ''),
    ('EXAM', 'exam.midterm_absent.makeup_factor', '期中旷考补考折算系数', '0.90', 'DECIMAL', None, ''),
    ('WARNING', 'warning.semester_gpa.threshold', '学期 GPA 预警阈值', '1.5', 'DECIMAL', None, '学期 GPA 小于该值触发'),
    ('WARNING', 'warning.year_fail.ratio', '学年不及格学分比例阈值', '0.50', 'DECIMAL', None, '严格大于该比例触发'),
    ('WARNING', 'warning.two_year_fail.ratio', '两学年累计不及格比例阈值', '0.25', 'DECIMAL', None, '大于等于该比例触发'),
    ('WARNING', 'warning.notice.parent_channel', '家长通知渠道', 'STATION', 'STRING', None, '仅站内/打印，不接真实短信'),
    ('MINOR', 'minor.degree.gpa_threshold', '辅修学位 GPA 门槛', '3.0', 'DECIMAL', None, ''),
    ('MINOR', 'minor.course.gpa_threshold', '辅修课程 GPA 门槛', '2.5', 'DECIMAL', None, ''),
    ('MINOR', 'minor.extend.max_years', '辅修延长年限', '1', 'INT', '年', ''),
    ('MINOR', 'minor.degree.note_on_diploma', '辅修学位在主证注明', 'true', 'BOOLEAN', None, ''),
    ('EXEMPTION', 'exemption.gpa_threshold', '免听/免修 GPA 门槛', '2.5', 'DECIMAL', None, ''),
    ('EXEMPTION', 'exemption.assignment.required', '免听须完成作业实验', 'true', 'BOOLEAN', None, ''),
    ('SCHOLARSHIP', 'scholarship.exclude.public_elective', '奖学金剔除院选课', 'true', 'BOOLEAN', None, ''),
    ('SCHOLARSHIP', 'scholarship.exclude.retake', '奖学金剔除重修课', 'true', 'BOOLEAN', None, ''),
    ('SCHOLARSHIP', 'scholarship.level.excellent', '等级成绩折算-优秀', '95', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.level.good', '等级成绩折算-良好', '85', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.level.medium', '等级成绩折算-中等', '75', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.level.pass', '等级成绩折算-及格', '65', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.ratio.special', '特等奖比例', '0.01', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.ratio.first', '一等奖比例', '0.03', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.ratio.second', '二等奖比例', '0.07', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.ratio.third', '三等奖比例', '0.11', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.min_score.special', '特等奖单科最低分', '75', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.min_score.first', '一等奖单科最低分', '70', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.min_score.second', '二等奖单科最低分', '65', 'DECIMAL', None, ''),
    ('SCHOLARSHIP', 'scholarship.min_score.third', '三等奖单科最低分', '60', 'DECIMAL', None, ''),
    ('SCHEDULE', 'schedule.slot.days', '排课星期位图宽度', '7', 'INT', '天', ''),
    ('SCHEDULE', 'schedule.slot.periods', '每日节次', '12', 'INT', '节', ''),
    ('SCHEDULE', 'schedule.max_backtrack_nodes', '排课回溯节点上限', '200000', 'INT', '个', ''),
    ('SCHEDULE', 'schedule.max_seconds', '单次排课时间上限', '30', 'INT', '秒', ''),
    ('WORKFLOW', 'workflow.task.timeout_hours', '审批待办超时小时数', '48', 'INT', '小时', '催办判定'),
    ('WORKFLOW', 'workflow.urge.max_times', '最大催办次数', '3', 'INT', '次', ''),
    ('WORKFLOW', 'workflow.withdraw.allowed', '允许撤回申请', 'true', 'BOOLEAN', None, ''),
]

# 年级、学期
GRADES = [(1, 2022, '2022级', 2022), (2, 2023, '2023级', 2023), (3, 2024, '2024级', 2024), (4, 2025, '2025级', 2025)]

TERMS = [
    (1, '2022-2023-1', '2022-2023', 1, '2022-09-01', '2023-01-15', 18, 0),
    (2, '2022-2023-2', '2022-2023', 2, '2023-02-20', '2023-07-10', 18, 0),
    (3, '2023-2024-1', '2023-2024', 1, '2023-09-01', '2024-01-15', 18, 0),
    (4, '2023-2024-2', '2023-2024', 2, '2024-02-26', '2024-07-12', 18, 0),
    (5, '2024-2025-1', '2024-2025', 1, '2024-09-02', '2025-01-17', 18, 0),
    (6, '2024-2025-2', '2024-2025', 2, '2025-02-24', '2025-07-11', 18, 0),
    (7, '2025-2026-1', '2025-2026', 1, '2025-09-01', '2026-01-16', 18, 1),
    (8, '2025-2026-2', '2025-2026', 2, '2026-02-23', '2026-07-10', 18, 0),
]

# 专业
MAJORS = [
    (1, 'SE', '软件工程', 1, 'ENGINEERING', '工学学士', 'FULL_TIME', '4.0', '165.0', '20000.00', 1, 1, '2022 级起按 165 学分培养'),
    (2, 'CS', '计算机科学与技术', 1, 'ENGINEERING', '工学学士', 'FULL_TIME', '4.0', '165.0', '20000.00', 1, 2, ''),
    (3, 'BA', '工商管理', 4, 'ECONOMICS', '管理学学士', 'FULL_TIME', '4.0', '160.0', '18000.00', 1, 3, ''),
]

DIRECTIONS = [
    (1, 1, 'SE-DEV', '软件开发方向', 1, 1),
    (2, 1, 'SE-QA', '软件测试与质量方向', 1, 2),
]

# 课程类别：1-6 一级大类，7-9 为任意选修课子类
CATEGORIES = [
    (1, 0, 'GENERAL_REQUIRED', '通识教育必修课', 1, 'GENERAL_REQUIRED', 0, 0, 0, 1),
    (2, 0, 'DISCIPLINE_REQUIRED', '学科（专业）基础必修课', 1, 'DISCIPLINE_REQUIRED', 0, 0, 0, 2),
    (3, 0, 'MAJOR_REQUIRED', '专业应用方向必修课', 1, 'MAJOR_REQUIRED', 0, 0, 0, 3),
    (4, 0, 'ELECTIVE', '任意选修课', 1, 'ELECTIVE', 0, 0, 0, 4),
    (5, 0, 'PRACTICE', '技术技能型实践环节', 1, 'PRACTICE', 0, 0, 0, 5),
    (6, 0, 'THESIS', '毕业设计（论文）', 1, 'THESIS', 0, 0, 0, 6),
    (7, 4, 'MAJOR_EXTENSION', '专业拓展选修', 2, 'ELECTIVE', 0, 0, 1, 1),
    (8, 4, 'PUBLIC_ELECTIVE', '院公共选修课', 2, 'ELECTIVE', 1, 0, 0, 2),
    (9, 4, 'SPECIAL', '专项课', 2, 'ELECTIVE', 0, 1, 0, 3),
]

# 课程：(课程号, 课程名, 类别, 学分, 学期, 考核, 记分方式, 课程类型, 理论学时, 实验学时, 实践周, 是否公共基础, 是否可补考)
COURSES = [
    ('MA101', '高等数学（上）', 1, 4.0, 1, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 1, 1),
    ('EN101', '大学英语（一）', 1, 4.0, 1, 'EXAM', 'TWO_LEVEL', 'THEORY', 64, 0, 0, 1, 1),
    ('IP101', '思想道德与法治', 1, 3.0, 1, 'CHECK', 'FIVE_LEVEL', 'THEORY', 48, 0, 0, 0, 1),
    ('ML101', '军事理论', 1, 2.0, 1, 'CHECK', 'FIVE_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('PE101', '大学体育（一）', 1, 1.0, 1, 'CHECK', 'FIVE_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('MA102', '高等数学（下）', 1, 4.0, 2, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 1, 1),
    ('EN102', '大学英语（二）', 1, 4.0, 2, 'EXAM', 'TWO_LEVEL', 'THEORY', 64, 0, 0, 1, 1),
    ('PH101', '大学物理', 1, 4.0, 2, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 1, 1),
    ('MA103', '线性代数', 1, 3.0, 2, 'EXAM', 'HUNDRED', 'THEORY', 48, 0, 0, 0, 1),
    ('IP102', '中国近现代史纲要', 1, 3.0, 2, 'CHECK', 'FIVE_LEVEL', 'THEORY', 48, 0, 0, 0, 1),
    ('IP103', '马克思主义基本原理', 1, 3.0, 3, 'EXAM', 'HUNDRED', 'THEORY', 48, 0, 0, 0, 1),
    ('IP104', '毛泽东思想和中国特色社会主义理论体系概论', 1, 3.0, 4, 'CHECK', 'FIVE_LEVEL', 'THEORY', 48, 0, 0, 0, 1),
    ('MA104', '概率论与数理统计', 1, 3.0, 4, 'EXAM', 'HUNDRED', 'THEORY', 48, 0, 0, 0, 1),
    ('CS101', '程序设计基础', 2, 4.0, 1, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 1, 1),
    ('MA201', '离散数学', 2, 3.0, 2, 'EXAM', 'HUNDRED', 'THEORY', 48, 0, 0, 0, 1),
    ('CS201', '数据结构', 2, 4.0, 3, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('CS202', '面向对象程序设计', 2, 4.0, 3, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('CS203', '计算机组成原理', 2, 4.0, 3, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('CS301', '操作系统', 2, 4.0, 4, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('CS302', '计算机网络', 2, 4.0, 4, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('CS303', '数据库原理', 2, 4.0, 4, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('CS304', '算法设计与分析', 2, 4.0, 5, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('SE301', '软件工程导论', 3, 3.0, 3, 'CHECK', 'FIVE_LEVEL', 'THEORY', 48, 0, 0, 0, 1),
    ('SE302', '软件需求工程', 3, 4.0, 4, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('SE303', '软件设计与体系结构', 3, 4.0, 5, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('SE304', '软件测试', 3, 4.0, 5, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('SE305', '软件质量保证', 3, 3.0, 6, 'CHECK', 'FIVE_LEVEL', 'THEORY', 48, 0, 0, 0, 1),
    ('SE306', '人机交互', 3, 3.0, 6, 'CHECK', 'FIVE_LEVEL', 'THEORY', 48, 0, 0, 0, 1),
    ('SE307', '软件架构设计', 3, 4.0, 7, 'EXAM', 'HUNDRED', 'THEORY', 64, 0, 0, 0, 1),
    ('SE308', '云计算与分布式系统', 3, 3.0, 7, 'EXAM', 'HUNDRED', 'THEORY', 48, 0, 0, 0, 1),
    ('SE401', '软件项目管理', 7, 2.0, 6, 'CHECK', 'FIVE_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('SE402', '大数据技术导论', 7, 2.0, 7, 'CHECK', 'FIVE_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('SE403', '人工智能导论', 7, 2.0, 7, 'CHECK', 'FIVE_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('SE404', '移动应用开发', 7, 2.0, 7, 'CHECK', 'FIVE_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('GE201', '中国传统文化', 8, 2.0, 3, 'CHECK', 'TWO_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('GE202', '艺术鉴赏', 8, 2.0, 5, 'CHECK', 'TWO_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('GE203', '生态文明与可持续发展', 8, 2.0, 6, 'CHECK', 'TWO_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('GE204', '大学语文', 8, 2.0, 4, 'CHECK', 'TWO_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('SP302', '项目管理实务', 9, 2.0, 7, 'CHECK', 'FIVE_LEVEL', 'THEORY', 32, 0, 0, 0, 1),
    ('PR101', '军事训练', 5, 2.0, 1, 'CHECK', 'FIVE_LEVEL', 'PRACTICE', 0, 0, 2, 0, 0),
    ('PR102', '程序设计实验', 5, 1.0, 1, 'CHECK', 'FIVE_LEVEL', 'EXPERIMENT', 0, 16, 0, 0, 0),
    ('PR103', '数据结构实验', 5, 1.0, 3, 'CHECK', 'FIVE_LEVEL', 'EXPERIMENT', 0, 16, 0, 0, 0),
    ('PR104', '数据库课程设计', 5, 4.0, 4, 'CHECK', 'FIVE_LEVEL', 'PRACTICE', 0, 0, 4, 0, 0),
    ('PR105', '生产实习', 5, 9.0, 6, 'CHECK', 'FIVE_LEVEL', 'PRACTICE', 0, 0, 9, 0, 0),
    ('PR106', '专业综合实训', 5, 9.0, 7, 'CHECK', 'FIVE_LEVEL', 'PRACTICE', 0, 0, 9, 0, 0),
    ('PR107', '毕业实习', 5, 11.0, 7, 'CHECK', 'FIVE_LEVEL', 'PRACTICE', 0, 0, 11, 0, 0),
    ('TH401', '毕业设计（论文）', 6, 6.0, 8, 'CHECK', 'FIVE_LEVEL', 'THESIS', 0, 0, 12, 0, 0),
]

TEACHER_NAMES = ['李建国', '王秀英', '张伟', '刘洋', '陈静', '杨帆', '赵磊', '黄敏', '周涛', '吴丹',
                 '徐强', '孙丽', '马超', '朱琳', '胡军', '郭婷', '何平', '高翔', '林芳', '罗鹏']
SURNAMES = ['张', '王', '李', '赵', '刘', '陈', '杨', '黄', '周', '吴', '徐', '孙', '马', '朱', '胡', '郭', '何', '高', '林', '罗']
GIVEN = ['子涵', '雨欣', '浩然', '思远', '嘉怡', '宇航', '梦琪', '俊杰', '欣怡', '天宇',
         '诗涵', '博文', '雅静', '志强', '晓彤', '家豪', '若曦', '建华', '思琪', '明轩',
         '佳慧', '泽宇', '雨桐', '子豪', '静怡', '文博', '雨萱', '昊天', '梦瑶', '国栋']

COURSE_BY_CODE = {c[0]: c for c in COURSES}
COURSE_ID = {c[0]: idx + 1 for idx, c in enumerate(COURSES)}
COURSE_TERM = {c[0]: c[4] for c in COURSES}
COURSE_MODE = {c[0]: c[6] for c in COURSES}
COURSE_TEACHER = {c[0]: (idx % 20) + 1 for idx, c in enumerate(COURSES)}
PPC_ID = {c[0]: idx + 1 for idx, c in enumerate(COURSES)}   # plan_program_course.id


def course_hours(c):
    """返回 (总学时, 理论, 实验, 实践学时)。集中实践按 1 周=20 学时展示。"""
    th, exp, weeks = c[8], c[9], c[10]
    if weeks:
        return weeks * 20, 0, 0, weeks * 20
    return th + exp, th, exp, 0


def class_credit(code):
    return COURSE_BY_CODE[code][3]


# ---------------------------------------------------------------------------
# 02_data.sql
# ---------------------------------------------------------------------------

DEL_02 = [
    'plan_credit_substitution', 'plan_credit_requirement', 'plan_course_prerequisite',
    'plan_program_course', 'plan_program', 'base_course_prerequisite', 'base_course_link',
    'base_teacher_course', 'base_student', 'base_teacher', 'base_class', 'base_major_direction',
    'base_major', 'base_course', 'base_course_category', 'base_time_slot', 'base_classroom',
    'base_building', 'base_grade', 'base_term', 'sys_rule_config', 'sys_dict_data',
    'sys_dict_type', 'sys_role_menu', 'sys_menu', 'sys_user_role', 'sys_role', 'sys_user', 'sys_dept',
]


def build_02():
    L = []
    L.append('-- ===========================================================')
    L.append('-- 教务系统初始化数据（基础数据 / 系统 / 规则参数）')
    L.append('-- 生成脚本：tools/gen_seed.py；可重复执行（先 DELETE 再 INSERT）')
    L.append('-- ===========================================================')
    L.append('USE jwc;')
    L.append('SET NAMES utf8mb4;')
    L.append('')
    L.append('-- 按依赖反序清理本脚本涉及的表')
    for t in DEL_02:
        L.append('DELETE FROM `%s`;' % t)
    L.append('')

    # ---- 院系 ----
    L += section('1. 院系/部门 sys_dept')
    rows = [(d[0], d[1], d[2], d[3], d[4], d[5], d[6], d[7], d[8], d[9], d[10], d[11]) for d in DEPTS]
    L += insert_stmt('sys_dept', ['id', 'parent_id', 'ancestors', 'dept_code', 'dept_name', 'dept_type',
                                  'leader_name', 'phone', 'email', 'sort_no', 'status', 'remark'], rows)

    # ---- 用户 ----
    L += section('2. 用户 sys_user（admin/jwc/secretary + 教师 + 学生，密码 123456）')
    users = [
        (1, 'admin', '系统管理员', 'ADMIN', 3, '13500000001', 'admin@example.edu.cn', 1),
        (2, 'jwc', '教务管理员', 'ADMIN', 3, '13500000002', 'jwc@example.edu.cn', 1),
        (3, 'secretary', '系部教学秘书', 'ADMIN', 1, '13500000003', 'secretary@example.edu.cn', 2),
    ]
    for t in range(1, 21):
        users.append((3 + t, 'T20%02d' % t, TEACHER_NAMES[t - 1], 'TEACHER', 1 if t <= 15 else 2,
                      '137%08d' % t, 't20%02d@example.edu.cn' % t, 1 if t % 2 else 2))
    for s in range(1, 61):
        no = '2022%04d' % s
        users.append((23 + s, no, SURNAMES[(s - 1) % 20] + GIVEN[((s - 1) * 7) % 30], 'STUDENT', 1,
                      '139%08d' % s, no + '@example.com', 1 if s % 2 else 2))
    rows = [(u[0], u[1], PWD_HASH, u[2], u[3], u[4], u[5], u[6], u[7], 1,
             '2025-09-01 08:00:00', '初始化账号') for u in users]
    L += insert_stmt('sys_user', ['id', 'username', 'password', 'real_name', 'user_type', 'dept_id',
                                  'phone', 'email', 'gender', 'status', 'pwd_update_time', 'remark'], rows)

    # ---- 角色 ----
    L += section('3. 角色 sys_role / 用户角色 sys_user_role / 菜单 / 角色菜单')
    L += insert_stmt('sys_role', ['id', 'role_code', 'role_name', 'data_scope', 'is_builtin', 'sort_no', 'status', 'remark'],
                     [(r[0], r[1], r[2], r[3], r[4], r[5], 1, r[6]) for r in ROLES])
    ur = [(1, 1), (2, 2), (3, 3)]
    for t in range(1, 21):
        ur.append((3 + t, 4))
    for s in range(1, 61):
        ur.append((23 + s, 5))
    L += insert_stmt('sys_user_role', ['user_id', 'role_id'], ur)

    L += insert_stmt('sys_menu', ['id', 'parent_id', 'menu_name', 'menu_type', 'path', 'component', 'perm',
                                  'icon', 'sort_no', 'visible', 'keep_alive', 'status'],
                     [(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11]) for m in MENUS])
    rm = []
    for rid, mids in ROLE_MENUS.items():
        for mid in mids:
            rm.append((rid, mid))
    L += insert_stmt('sys_role_menu', ['role_id', 'menu_id'], rm)

    # ---- 字典 ----
    L += section('4. 字典 sys_dict_type / sys_dict_data')
    dt_rows = [(i + 1, d[0], d[1], 1) for i, d in enumerate(DICTS)]
    L += insert_stmt('sys_dict_type', ['id', 'dict_code', 'dict_name', 'status'], dt_rows)
    dd = []
    for i, d in enumerate(DICTS):
        for item in d[2]:
            dd.append((i + 1, item[1], item[0], item[2], 1, 1))
    L += insert_stmt('sys_dict_data', ['dict_type_id', 'dict_label', 'dict_value', 'dict_sort', 'is_default', 'status'], dd)

    # ---- 规则参数 ----
    L += section('5. 规则参数 sys_rule_config（%d 个键）' % len(RULES))
    rr = []
    for r in RULES:
        rr.append((r[0], r[1], r[2], r[3], r[4], r[5], 0, 1, 1, 1, r[6] or r[2]))
    L += insert_stmt('sys_rule_config', ['rule_group', 'config_key', 'config_name', 'config_value',
                                        'value_type', 'unit', 'effective_term_id', 'version',
                                        'editable', 'status', 'remark'], rr)

    # ---- 年级 / 学期 ----
    L += section('6. 年级 base_grade / 学期 base_term（8 个学期，当前 2025-2026-1）')
    L += insert_stmt('base_grade', ['id', 'grade_year', 'grade_name', 'enrollment_year', 'status'],
                     [(g[0], g[1], g[2], g[3], 1) for g in GRADES])
    L += insert_stmt('base_term', ['id', 'term_code', 'academic_year', 'term_no', 'start_date', 'end_date',
                                   'teaching_weeks', 'is_current', 'status'],
                     [(t[0], t[1], t[2], t[3], t[4], t[5], t[6], t[7], 1) for t in TERMS])

    # ---- 专业 / 方向 / 班级 ----
    L += section('7. 专业 base_major / 方向 base_major_direction / 班级 base_class')
    L += insert_stmt('base_major', ['id', 'major_code', 'major_name', 'dept_id', 'discipline_type', 'degree_type',
                                    'study_form', 'standard_duration', 'graduation_credits', 'annual_tuition',
                                    'status', 'sort_no', 'remark'],
                     [(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], m[12]) for m in MAJORS])
    L += insert_stmt('base_major_direction', ['id', 'major_id', 'direction_code', 'direction_name', 'status', 'sort_no'],
                     [(d[0], d[1], d[2], d[3], d[4], d[5]) for d in DIRECTIONS])

    tch_rows = [(t, 'T20%02d' % t, 3 + t, TEACHER_NAMES[t - 1], 1 if t % 2 else 2,
                 1 if t <= 15 else 2, ['教授', '副教授', '讲师', '副教授', '讲师'][t % 5],
                 ['博士', '硕士', '硕士', '博士'][t % 4], '137%08d' % t,
                 't20%02d@example.edu.cn' % t, 'FULL_TIME',
                 '%d-09-01' % (2005 + (t % 15)), 1) for t in range(1, 21)]
    L += insert_stmt('base_teacher', ['id', 'teacher_no', 'user_id', 'teacher_name', 'gender', 'dept_id', 'title',
                                      'degree', 'phone', 'email', 'teacher_type', 'hire_date', 'status'], tch_rows)
    L += insert_stmt('base_class', ['id', 'class_code', 'class_name', 'major_id', 'direction_id', 'grade_year',
                                    'dept_id', 'counselor_teacher_id', 'expected_graduate_year', 'status'],
                     [(1, 'SE2022-1', '软件工程2022级1班', 1, 1, 2022, 1, 1, 2026, 1),
                      (2, 'SE2022-2', '软件工程2022级2班', 1, 2, 2022, 1, 2, 2026, 1)])

    # ---- 教学楼 / 教室 / 时间片 ----
    L += section('8. 教学楼 / 教室（2 栋×10 间）/ 时间片（周一至周五 1-12 节）')
    L += insert_stmt('base_building', ['id', 'building_code', 'building_name', 'campus', 'address', 'floors', 'status'],
                     [(1, 'EAST', '东教学楼', '主校区', '学府路 1 号', 6, 1),
                      (2, 'WEST', '西教学楼', '主校区', '学府路 2 号', 6, 1)])
    room_defs = [('101', 60, 60, 'MULTIMEDIA'), ('102', 60, 60, 'MULTIMEDIA'),
                 ('103', 60, 60, 'MULTIMEDIA'), ('104', 60, 60, 'MULTIMEDIA'),
                 ('105', 60, 60, 'LAB'), ('201', 100, 90, 'MULTIMEDIA'),
                 ('202', 100, 90, 'MULTIMEDIA'), ('203', 100, 90, 'COMPUTER'),
                 ('301', 200, 180, 'MULTIMEDIA'), ('302', 200, 180, 'LAB')]
    room_rows = []
    rid = 0
    for b, bcode in ((1, 'EAST'), (2, 'WEST')):
        for no, cap, exam, rtype in room_defs:
            rid += 1
            room_rows.append((rid, b, no, '%s-%s' % (bcode, no), int(no[0]), cap, exam, rtype, 1))
    L += insert_stmt('base_classroom', ['id', 'building_id', 'room_no', 'room_name', 'floor_no', 'capacity',
                                        'exam_capacity', 'room_type', 'status'], room_rows)
    slots = []
    sid = 0
    for day in range(1, 6):
        for blk in range(1, 7):
            sid += 1
            sh, sm = 7 + (blk - 1) * 2, 0
            if blk == 1:
                st, et = '08:00:00', '09:40:00'
            elif blk == 2:
                st, et = '10:00:00', '11:40:00'
            elif blk == 3:
                st, et = '14:00:00', '15:40:00'
            elif blk == 4:
                st, et = '16:00:00', '17:40:00'
            elif blk == 5:
                st, et = '19:00:00', '20:40:00'
            else:
                st, et = '20:50:00', '22:30:00'
            slots.append((sid, ['MON', 'TUE', 'WED', 'THU', 'FRI'][day - 1] + '-%02d-%02d' % (blk * 2 - 1, blk * 2),
                          day, blk * 2 - 1, blk * 2, st, et, 'THEORY', sid, 1))
    L += insert_stmt('base_time_slot', ['id', 'slot_code', 'day_of_week', 'section_start', 'section_end',
                                        'start_time', 'end_time', 'slot_type', 'sort_no', 'status'], slots)

    # ---- 课程类别 / 课程 ----
    L += section('9. 课程类别 base_course_category（六大类 + 院选/专业拓展/专项子类）')
    L += insert_stmt('base_course_category', ['id', 'parent_id', 'category_code', 'category_name', 'level',
                                              'category_type', 'is_public_elective', 'is_special',
                                              'is_major_extension', 'sort_no', 'status'],
                     [(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8], c[9], 1) for c in CATEGORIES])

    L += section('10. 课程 base_course（%d 门，学分合计 %.1f）' % (len(COURSES), sum(c[3] for c in COURSES)))
    crows = []
    for i, c in enumerate(COURSES):
        total, th, exp, prac = course_hours(c)
        crows.append((i + 1, c[0], c[1], c[2], 1, c[7], dec1(c[3]), total, th, exp, prac,
                      dec1(c[10]), c[5], c[6], c[12], c[11], 1))
    L += insert_stmt('base_course', ['id', 'course_code', 'course_name', 'category_id', 'dept_id', 'course_type',
                                     'credit', 'total_hours', 'theory_hours', 'experiment_hours', 'practice_hours',
                                     'practice_weeks', 'assess_type', 'score_mode', 'makeup_allowed',
                                     'is_public_basic', 'status'], crows)

    # 先修 / 捆绑
    prereq = [('CS201', 'CS101'), ('CS202', 'CS101'), ('CS301', 'CS201'),
              ('CS303', 'CS201'), ('SE302', 'SE301'), ('CS304', 'CS201')]
    L += insert_stmt('base_course_prerequisite', ['course_id', 'pre_course_id', 'min_score', 'allow_concurrent'],
                     [(COURSE_ID[a], COURSE_ID[b], '60.00', 0) for a, b in prereq])
    L += insert_stmt('base_course_link', ['course_id', 'linked_course_id', 'link_type', 'must_together', 'remark'],
                     [(COURSE_ID['CS101'], COURSE_ID['PR102'], 'THEORY_LAB', 1, '理论+实验捆绑'),
                      (COURSE_ID['CS201'], COURSE_ID['PR103'], 'THEORY_LAB', 1, '理论+实验捆绑')])

    # 教师任课资格
    tc = []
    seen = set()
    for i, c in enumerate(COURSES):
        tid = (i % 20) + 1
        if (tid, c[0]) not in seen:
            tc.append((tid, i + 1, 1, 0))
            seen.add((tid, c[0]))
    L += insert_stmt('base_teacher_course', ['teacher_id', 'course_id', 'can_teach', 'priority'], tc)

    # ---- 学生 60 人 ----
    L += section('11. 学生 base_student（软件工程 2022 级 2 班共 60 人）')
    srows = []
    for s in range(1, 61):
        birth = datetime.date(2003, 9, 1) + datetime.timedelta(days=(s - 1) * 6)
        cls = 1 if s <= 30 else 2
        direction = 1 if cls == 1 else 2
        name = SURNAMES[(s - 1) % 20] + GIVEN[((s - 1) * 7) % 30]
        srows.append((s, '2022%04d' % s, 23 + s, name, 1 if s % 2 else 2, birth.isoformat(),
                      '350102%s%04d' % (birth.strftime('%Y%m%d'), s), '139%08d' % s,
                      '2022%04d@example.com' % s, 1, 1, direction, cls, 2022, 'FULL_TIME', '2022-09-01',
                      '2026-06-30', '2028-08-31', 'ENROLLED', '共青团员' if s % 7 else '中共党员', '汉族',
                      '福建省福州市', '福建省福州市鼓楼区学府路 %d 号' % s, name[0] + ('父' if s % 2 else '母'),
                      '136%08d' % s, '中国建设银行', '62170000%08d' % s, 1))
    L += insert_stmt('base_student', ['id', 'student_no', 'user_id', 'student_name', 'gender', 'birth_date',
                                      'id_card_no', 'phone', 'email', 'dept_id', 'major_id', 'direction_id',
                                      'class_id', 'grade_year', 'study_form', 'enrollment_date',
                                      'expected_graduation_date', 'max_study_end_date', 'study_status',
                                      'political_status', 'nationality', 'native_place', 'address',
                                      'guardian_name', 'guardian_phone', 'bank_name', 'bank_account', 'status'], srows)

    # ---- 培养方案 ----
    L += section('12. 培养方案 plan_program / 方案课程 / 先修 / 分类学分要求 / 学分替代')
    L += insert_stmt('plan_program', ['id', 'program_code', 'program_name', 'major_id', 'direction_id',
                                      'grade_year', 'study_form', 'version_no', 'total_credits', 'duration_years',
                                      'status', 'effective_term_id', 'published_by', 'published_time', 'dept_id', 'remark'],
                     [(1, 'SE-2022', '软件工程专业2022级培养方案', 1, None, 2022, 'FULL_TIME', 1, '165.0', '4.0',
                       'PUBLISHED', 1, 1, '2022-06-20 10:00:00', 1, '2022 版，覆盖 8 个学期，总学分 165')])

    ppc = []
    term_sort = {}
    for i, c in enumerate(COURSES):
        tno = c[4]
        term_sort[tno] = term_sort.get(tno, 0) + 1
        attr = 'ELECTIVE' if c[2] in (7, 8, 9) else 'REQUIRED'
        total, th, exp, prac = course_hours(c)
        ppc.append((i + 1, 1, i + 1, tno, c[2], dec1(c[3]), total, th, exp, prac, c[5], attr, term_sort[tno]))
    L += insert_stmt('plan_program_course', ['id', 'program_id', 'course_id', 'term_no', 'category_id', 'credit',
                                             'total_hours', 'theory_hours', 'experiment_hours', 'practice_hours',
                                             'assess_type', 'course_attr', 'sort_no'], ppc)
    L += insert_stmt('plan_course_prerequisite', ['program_course_id', 'pre_program_course_id', 'min_score', 'allow_concurrent'],
                     [(PPC_ID[a], PPC_ID[b], '60.00', 0) for a, b in prereq])

    cat_credit = {}
    for c in COURSES:
        cat_credit[c[2]] = cat_credit.get(c[2], 0.0) + c[3]
    req = [
        (1, cat_credit[1], 0.0, '通识教育必修课'),
        (2, cat_credit[2], 0.0, '学科（专业）基础必修课'),
        (3, cat_credit[3], 0.0, '专业应用方向必修课'),
        (4, cat_credit.get(7, 0.0) + cat_credit.get(9, 0.0), 0.0,
         '任意选修课中的专业拓展选修与专项课；院选 8 学分单列'),
        (5, cat_credit[5], 0.0, '技术技能型实践环节'),
        (6, cat_credit[6], 0.0, '毕业设计（论文）'),
        (8, 8.0, 0.0, '院公共选修课要求 8 学分'),
    ]
    assert abs(sum(r[1] for r in req) - TOTAL_CREDIT) < 1e-6, sum(r[1] for r in req)
    L += insert_stmt('plan_credit_requirement', ['program_id', 'category_id', 'required_credits', 'elective_credits', 'remark'],
                     [(1, r[0], dec1(r[1]), dec1(r[2]), r[3]) for r in req])
    L += insert_stmt('plan_credit_substitution', ['program_id', 'source_category_id', 'target_category_id',
                                                  'max_credits', 'effective_term_id', 'status', 'remark'],
                     [(1, 7, 8, '4.0', 1, 1, '专业拓展选修可替代院选，最多 4 学分')])
    return L


# ---------------------------------------------------------------------------
# 03_demo_business.sql
# ---------------------------------------------------------------------------

DEL_03 = ['warn_record', 'warn_batch', 'grade_record', 'enroll_withdraw_apply', 'enroll_selection',
          'enroll_round_class', 'enroll_round_scope', 'enroll_round', 'teach_schedule',
          'teach_class_scope', 'teach_class_teacher', 'teach_class', 'teach_course_plan']

TERM_CODE = {t[0]: t[1] for t in TERMS}

# 有成绩的 20 门课：(课程号, 修读学期)
GRADED = [('MA101', 1), ('EN101', 1), ('IP101', 1), ('CS101', 1),
          ('MA102', 2), ('PH101', 2), ('EN102', 2), ('MA201', 2),
          ('CS201', 3), ('CS202', 3), ('SE301', 3), ('IP103', 3),
          ('CS301', 4), ('CS302', 4), ('MA104', 4), ('SE302', 4),
          ('SE303', 5), ('SE304', 5), ('SE305', 6), ('SE306', 6)]

# 当前学期（2025-2026-1）教学班：
# (教学班ID, 课程号, 班序号, 容量, 教室ID, 时间片ID列表, 轮次ID, 本轮容量上限, 预留座位)
CURRENT = [
    (23, 'PR107', 1, 100, 1, [4, 26], 1, None, 0),
    (24, 'PR106', 1, 50, 6, [7, 26], 1, 48, 2),
    (25, 'SE307', 1, 40, 16, [14, 15], 1, None, 0),
    (26, 'SE307', 2, 40, 17, [14, 15], 1, None, 0),
    (27, 'SE308', 1, 60, 9, [19, 20], 1, None, 0),
    (28, 'SE402', 1, 40, 2, [1], 2, None, 0),
    (29, 'SE402', 2, 40, 3, [1], 2, None, 0),
    (30, 'SE403', 1, 40, 11, [8], 2, None, 0),
    (31, 'SE403', 2, 40, 12, [8], 2, None, 0),
    (32, 'SE404', 1, 30, 7, [25], 2, None, 0),
    (33, 'SE404', 2, 30, 8, [25], 2, None, 0),
    (34, 'SP302', 1, 40, 17, [13], 2, None, 0),
]


def build_03():
    L = ['-- ===========================================================',
         '-- 教务系统演示业务数据（教学班 / 课表 / 选课 / 成绩 / 预警）',
         '-- 生成脚本：tools/gen_seed.py；可重复执行（先 DELETE 再 INSERT）',
         '-- 依赖 02_data.sql 中固定 ID 的基础数据与培养方案',
         '-- ===========================================================',
         'USE jwc;', 'SET NAMES utf8mb4;', '',
         '-- 按依赖反序清理本脚本涉及的表']
    for t in DEL_03:
        L.append('DELETE FROM `%s`;' % t)
    L.append('')

    # ---------- 教学班定义 ----------
    hist = [dict(id=i + 1, code=g[0], term=g[1]) for i, g in enumerate(GRADED)]
    hist_by_code = {h['code']: h for h in hist}
    retake = [dict(id=21, code='CS201', term=5, cap=10, sel=1, teacher=COURSE_TEACHER['CS201']),
              dict(id=22, code='MA101', term=5, cap=10, sel=1, teacher=COURSE_TEACHER['MA101'])]
    cur = []
    for cid, code, seq, cap, room_id, slots, rnd, cap_limit, reserved in CURRENT:
        base = COURSE_TEACHER[code]
        teacher = ((base - 1 + (9 if seq == 2 else 0)) % 20) + 1
        cur.append(dict(id=cid, code=code, seq=seq, cap=cap, room=room_id, slots=slots,
                        round=rnd, cap_limit=cap_limit, reserved=reserved, teacher=teacher,
                        credit=class_credit(code)))
    cinfo = {c['id']: c for c in cur}

    # 冲突自检：教师/教室同一时间片不能重复
    seen_t, seen_r = set(), set()
    for c in cur:
        for slot in c['slots']:
            assert (c['teacher'], slot) not in seen_t, ('teacher conflict', c['id'], slot)
            assert (c['room'], slot) not in seen_r, ('room conflict', c['id'], slot)
            seen_t.add((c['teacher'], slot))
            seen_r.add((c['room'], slot))

    # ---------- 选课记录 ----------
    sel_meta, sel_rows = [], []
    rng2 = random.Random(20250906)
    counter = {'seq': 0}
    class_meta = {}
    for h in hist:
        class_meta[h['id']] = (h['code'], h['term'], None)
    for r in retake:
        class_meta[r['id']] = (r['code'], r['term'], None)
    for c in cur:
        class_meta[c['id']] = (c['code'], 7, c['round'])

    def add_sel(sid, cid, term=None, status='SELECTED', choice=None, wait=None,
                selected='2025-09-02 10:00:00', withdrawn=None):
        code, cl_term, cl_round = class_meta[cid]
        term = term or cl_term
        counter['seq'] += 1
        sel_meta.append(dict(id=counter['seq'], student_id=sid, class_id=cid, status=status, term=term))
        sel_rows.append((counter['seq'], sid, term, cl_round, cid, COURSE_ID[code], 'NORMAL', status,
                         dec1(class_credit(code)), 1 if cl_round == 1 else 2, choice, wait, selected, withdrawn,
                         ('%.10f' % rng2.random()) if cl_round == 2 and status == 'SELECTED' else None,
                         'PAID', None, None, None, 0, None))

    for s in range(1, 61):
        add_sel(s, 23)                       # 毕业实习（必修，全体）
        if s <= 48:
            add_sel(s, 24)                   # 专业综合实训（容量 50，前 48 人）
        k = 3 if s % 2 == 1 else 2
        choice = 0
        for j in range(k):
            cidx = (s + j * 5) % 6
            if cidx == 0:
                cid = 25 if s % 2 == 1 else 26
            elif cidx == 1:
                cid = 27
            elif cidx == 2:
                cid = 28 if s % 2 == 1 else 29
            elif cidx == 3:
                cid = 30 if s % 2 == 1 else 31
            elif cidx == 4:
                cid = 32 if s % 2 == 1 else 33
            else:
                cid = 34
            if s == 5 and cid == 34:         # 退选样例：该生先退掉项目管理实务
                continue
            choice += 1
            add_sel(s, cid, choice=choice)

    add_sel(5, 34, status='WITHDRAWN', selected=None, withdrawn='2025-09-10 09:30:00')  # 1 条退选
    add_sel(55, 24, status='WAITLIST', selected=None, wait=1)                          # 1 条候补

    # 部分学生加选 1 门，覆盖每人最多 6 门的上限
    cur_credit = {}
    for row in sel_rows:
        if row[2] == 7 and row[7] == 'SELECTED':
            cur_credit[row[1]] = cur_credit.get(row[1], 0) + float(row[8])
    taken = {(m['student_id'], m['class_id']) for m in sel_meta}
    taken_course = {(m['student_id'], class_meta[m['class_id']][0]) for m in sel_meta if m['term'] == 7}
    for s in range(3, 61, 4):
        for cid in (25, 26, 27, 28, 29, 30, 31, 32, 33, 34):
            code = class_meta[cid][0]
            if (s, cid) in taken or (s, code) in taken_course:
                continue
            if cur_credit.get(s, 0) + class_credit(code) > 30:   # selection.credits.max
                continue
            add_sel(s, cid, choice=4)
            taken.add((s, cid))
            taken_course.add((s, code))
            cur_credit[s] = cur_credit.get(s, 0) + class_credit(code)
            break

    # 历史学期选课记录：与 grade_record 的 20 门课一一对应，保证 selected_count 一致
    for h in hist:
        for s in range(1, 61):
            add_sel(s, h['id'], selected='%s 09:00:00' % TERMS[h['term'] - 1][4])
    add_sel(2, 21, selected='2024-09-03 09:00:00')
    add_sel(3, 22, selected='2024-09-03 09:00:00')

    scount = {}
    for m in sel_meta:
        if m['status'] == 'SELECTED':
            scount[m['class_id']] = scount.get(m['class_id'], 0) + 1

    # 当前学期每个学生 SELECTED 门数 3-6
    per_student = {}
    for m in sel_meta:
        if m['status'] == 'SELECTED' and m['term'] == 7:
            per_student[m['student_id']] = per_student.get(m['student_id'], 0) + 1
    assert min(per_student.values()) >= 3 and max(per_student.values()) <= 6, per_student

    # 当前学期每个学生 SELECTED 学分 15-30（selection.credits.min/max）
    per_credit = {}
    for row in sel_rows:
        if row[2] == 7 and row[7] == 'SELECTED':
            per_credit[row[1]] = per_credit.get(row[1], 0) + float(row[8])
    assert min(per_credit.values()) >= 15 and max(per_credit.values()) <= 30, per_credit

    # 唯一键 (student_id, course_id, term_id, selected_flag) 自检
    seen_key = set()
    for m in sel_meta:
        if m['status'] == 'SELECTED':
            key = (m['student_id'], class_meta[m['class_id']][0], m['term'])
            assert key not in seen_key, ('duplicate selected course', key)
            seen_key.add(key)

    # ---------- 开课计划 ----------
    t7codes = []
    for c in cur:
        if c['code'] not in t7codes:
            t7codes.append(c['code'])
    plan_id = {code: i + 1 for i, code in enumerate(t7codes)}
    L += section('1. 开课计划 teach_course_plan（当前学期 %d 门）' % len(t7codes))
    L += insert_stmt('teach_course_plan', ['id', 'plan_code', 'term_id', 'course_id', 'dept_id', 'program_id',
                                           'grade_year', 'major_id', 'direction_id', 'expected_class_count',
                                           'expected_students', 'status', 'remark'],
                     [(plan_id[code], 'TCP-2025-2026-1-%s' % code, 7, COURSE_ID[code], 1, 1, 2022, 1, None,
                       2 if code in ('SE307', 'SE402', 'SE403', 'SE404') else 1,
                       60 if code in ('PR107', 'PR106') else 35, 'APPROVED', '2025-2026-1 开课计划')
                      for code in t7codes])

    # ---------- 教学班 ----------
    L += section('2. 教学班 teach_class（历史 20 + 重修 2 + 当前学期 %d）' % len(cur))
    tc_rows = []
    for h in hist:
        c = COURSE_BY_CODE[h['code']]
        total = course_hours(c)[0]
        tc_rows.append((h['id'], None, '%s-%s-01' % (TERM_CODE[h['term']], h['code']),
                        '%s-01班' % c[1], COURSE_ID[h['code']], h['term'], 1, 'NORMAL', dec1(c[3]),
                        total, 60, scount.get(h['id'], 0), COURSE_TEACHER[h['code']], '主校区', 'CLOSED', 0,
                        '历史教学班（成绩演示）'))
    for r in retake:
        c = COURSE_BY_CODE[r['code']]
        total = course_hours(c)[0]
        tc_rows.append((r['id'], None, '%s-%s-R01' % (TERM_CODE[r['term']], r['code']),
                        '%s-重修班' % c[1], COURSE_ID[r['code']], r['term'], 1, 'RETAKE', dec1(c[3]),
                        total, r['cap'], scount.get(r['id'], 0), r['teacher'], '主校区', 'CLOSED', 0,
                        '重修/刷分教学班'))
    for c in cur:
        course = COURSE_BY_CODE[c['code']]
        total = course_hours(course)[0]
        tc_rows.append((c['id'], plan_id[c['code']], '2025-2026-1-%s-%02d' % (c['code'], c['seq']),
                        '%s-%02d班' % (course[1], c['seq']), COURSE_ID[c['code']], 7, 1, 'NORMAL',
                        dec1(c['credit']), total, c['cap'], scount.get(c['id'], 0), c['teacher'],
                        '主校区', 'OPEN', 0, '2025-2026-1 教学班'))
    L += insert_stmt('teach_class', ['id', 'plan_id', 'class_code', 'class_name', 'course_id', 'term_id', 'dept_id',
                                     'class_type', 'credit', 'total_hours', 'capacity', 'selected_count',
                                     'main_teacher_id', 'campus', 'status', 'version', 'remark'], tc_rows)

    tct, scopes = [], []
    for h in hist:
        total = course_hours(COURSE_BY_CODE[h['code']])[0]
        req = 1
        tct.append((h['id'], COURSE_TEACHER[h['code']], 'MAIN', total))
        scopes += [(h['id'], 'CLASS', 1, req), (h['id'], 'CLASS', 2, req)]
    for r in retake:
        total = course_hours(COURSE_BY_CODE[r['code']])[0]
        tct.append((r['id'], r['teacher'], 'MAIN', total))
        scopes += [(r['id'], 'CLASS', 1, 1), (r['id'], 'CLASS', 2, 1)]
    for c in cur:
        total = course_hours(COURSE_BY_CODE[c['code']])[0]
        req = 0 if COURSE_BY_CODE[c['code']][2] in (7, 8, 9) else 1
        tct.append((c['id'], c['teacher'], 'MAIN', total))
        scopes += [(c['id'], 'CLASS', 1, req), (c['id'], 'CLASS', 2, req)]
    L += insert_stmt('teach_class_teacher', ['class_id', 'teacher_id', 'teacher_role', 'teach_hours'], tct)
    L += insert_stmt('teach_class_scope', ['class_id', 'scope_type', 'ref_id', 'is_required'], scopes)

    # ---------- 课表 ----------
    L += section('3. 排课 teach_schedule（当前学期 %d 条，无教师/教室冲突）' % sum(len(c['slots']) for c in cur))
    sched = []
    for c in cur:
        stype = 'LAB' if c['code'] in ('PR106', 'PR107', 'SE404') else 'THEORY'
        for slot in c['slots']:
            sched.append((c['id'], 7, c['room'], slot, 1, 16, 'ALL', stype, 1))
    L += insert_stmt('teach_schedule', ['class_id', 'term_id', 'classroom_id', 'time_slot_id', 'week_start',
                                        'week_end', 'week_pattern', 'schedule_type', 'status'], sched)

    # ---------- 选课轮次 ----------
    L += section('4. 选课轮次 enroll_round（必修/院选/重修）+ 范围 + 开放班级')
    L += insert_stmt('enroll_round', ['id', 'term_id', 'round_code', 'round_name', 'round_type', 'mode',
                                      'scope_desc', 'start_time', 'end_time', 'lottery_time',
                                      'withdraw_start_time', 'withdraw_end_time', 'max_credits', 'min_credits',
                                      'allow_withdraw', 'status', 'sort_no'],
                     [(1, 7, 'R1-REQUIRED', '第1轮：专业必修课', 'REQUIRED', 'FIRST_COME',
                       '软件工程2022级必修/实践环节，先到先得', '2025-08-25 09:00:00', '2025-08-31 17:00:00',
                       None, '2025-09-01 09:00:00', '2025-09-12 17:00:00', '30.0', '15.0', 1, 'CLOSED', 1),
                      (2, 7, 'R2-ELECTIVE', '第2轮：专业拓展与院选课', 'ELECTIVE', 'LOTTERY',
                       '软件工程2022级选修课，抽签', '2025-08-25 09:00:00', '2025-08-31 17:00:00',
                       '2025-09-06 09:00:00', '2025-09-01 09:00:00', '2025-09-12 17:00:00',
                       '30.0', '15.0', 1, 'CLOSED', 2),
                      (3, 7, 'R3-RETAKE', '第3轮：重修/刷分', 'RETAKE', 'FIRST_COME',
                       '重修、刷分、补修，先到先得', '2025-09-08 09:00:00', '2025-09-12 17:00:00',
                       None, '2025-09-01 09:00:00', '2025-09-12 17:00:00', '30.0', '15.0', 1, 'CLOSED', 3)])
    L += insert_stmt('enroll_round_scope', ['round_id', 'scope_type', 'ref_id'],
                     [(r, 'GRADE', 1) for r in (1, 2, 3)])
    erc = []
    for i, c in enumerate(cur):
        erc.append((c['round'], c['id'], c['cap_limit'], c['reserved'], i + 1))
    L += insert_stmt('enroll_round_class', ['round_id', 'class_id', 'capacity_limit', 'reserved_seats', 'sort_no'], erc)

    # ---------- 选课记录 ----------
    n_sel = sum(1 for m in sel_meta if m['status'] == 'SELECTED')
    n_cur = sum(1 for m in sel_meta if m['status'] == 'SELECTED' and m['term'] == 7)
    L += section('5. 选课记录 enroll_selection（共 %d 条：SELECTED %d（当前学期 %d）/ WITHDRAWN 1 / WAITLIST 1）'
                 % (len(sel_rows), n_sel, n_cur))
    L += insert_stmt('enroll_selection', ['id', 'student_id', 'term_id', 'round_id', 'class_id', 'course_id',
                                          'apply_type', 'status', 'credits', 'priority_no', 'choice_no', 'wait_no',
                                          'selected_time', 'withdrawn_time', 'lottery_no', 'fee_status',
                                          'source_apply_id', 'credit_override_id', 'recognition_id',
                                          'version', 'remark'], sel_rows, chunk=150)

    wd = [m for m in sel_meta if m['status'] == 'WITHDRAWN'][0]
    L += section('6. 退选申请 enroll_withdraw_apply')
    L += insert_stmt('enroll_withdraw_apply', ['apply_no', 'selection_id', 'student_id', 'class_id', 'reason',
                                               'status', 'wf_instance_id', 'apply_time', 'finish_time', 'remark'],
                     [('WD20250910001', wd['id'], wd['student_id'], wd['class_id'], '课程时间冲突，申请退选',
                       'APPROVED', None, '2025-09-10 09:30:00', '2025-09-11 10:00:00', '演示退选样例')])

    # ---------- 成绩 ----------
    L += section('7. 成绩 grade_record（20 门课 × 60 人，含补考/重修/刷分/五级制/两级制样例）')
    rng = random.Random(SEED)
    ability = [76 + rng.gauss(0, 6) for _ in range(60)]
    diff = {'MA101': -4, 'MA102': -3, 'PH101': -2, 'MA201': -2, 'CS101': -2, 'CS201': -4,
            'CS202': -2, 'CS301': -2, 'CS302': -1, 'CS303': -1, 'IP101': 6, 'IP102': 5,
            'IP103': 3, 'PE101': 8, 'EN101': 2, 'EN102': 2, 'SE301': 1, 'SE305': 2, 'SE306': 2}
    overrides = {
        (1, 'CS101'): 52, (3, 'MA101'): 78,
        (4, 'MA101'): 59, (5, 'MA101'): 60, (6, 'MA101'): 90, (7, 'MA101'): 100,
        (2, 'CS201'): 48,
        (58, 'SE303'): 65, (58, 'SE304'): 41, (58, 'SE305'): 43, (58, 'SE306'): 52,
        (59, 'SE305'): 68, (59, 'SE306'): 38,
        (60, 'CS201'): 42, (60, 'CS202'): 55, (60, 'SE301'): 45, (60, 'IP103'): 58,
        (60, 'CS301'): 44, (60, 'MA104'): 58, (60, 'SE303'): 50,
    }
    grade_dicts = []

    def level_of(score):
        if score >= 90:
            return 'EXCELLENT', '4.50'
        if score >= 80:
            return 'GOOD', '3.50'
        if score >= 70:
            return 'MEDIUM', '2.50'
        if score >= 60:
            return 'PASS', '1.50'
        return 'FAIL', '0.00'

    def new_grade(student, class_id, code, term, score, teacher, record_type='NORMAL', attempt=1,
                  effective=1, archive=None, remark=None):
        mode = COURSE_MODE[code]
        credit = class_credit(code)
        g = dict(student_id=student, class_id=class_id, course_id=COURSE_ID[code], term_id=term,
                 usual=None, midterm=None, experiment=None, final=None, total=None, gp='0.00',
                 credit=dec1(credit), mode=mode, level=None, is_pass=0, exam_status='NORMAL',
                 midterm_absent=0, record_type=record_type, attempt_no=attempt,
                 archive_score=archive, archive_remark=remark, status='PUBLISHED',
                 submit_batch_id=None, teacher_id=teacher,
                 submitted_time='%s 18:00:00' % TERMS[term - 1][5],
                 audit_time='%s 10:00:00' % (datetime.date.fromisoformat(TERMS[term - 1][5]) + datetime.timedelta(days=10)).isoformat(),
                 is_effective=effective, version=0, remark=None)
        if mode == 'HUNDRED':
            g['total'] = dec2(score)
            g['usual'] = dec2(min(100, score + 4))
            g['final'] = dec2(max(0, score - 2))
            gpv = float(score) / 10 - 5
            g['gp'] = dec2(0.0 if gpv < 1 else gpv)   # 百分制绩点=成绩/10-5，<1 按 0
            g['is_pass'] = 1 if score >= 60 else 0
            g['archive_score'] = dec2(score) if archive is None else archive
        elif mode == 'FIVE_LEVEL':
            lv, gp = level_of(score)
            g['level'], g['gp'] = lv, gp
            g['is_pass'] = 0 if lv == 'FAIL' else 1
        else:
            g['level'] = 'QUALIFIED' if score >= 60 else 'UNQUALIFIED'
            g['is_pass'] = 1 if score >= 60 else 0
            g['gp'] = '0.00'
        if remark:
            g['archive_remark'] = remark
        grade_dicts.append(g)
        return g

    for s in range(1, 61):
        for code, term in GRADED:
            score = overrides.get((s, code))
            if score is None:
                score = int(round(ability[s - 1] + diff.get(code, 0) + rng.gauss(0, 7)))
                score = max(25, min(100, score))
            h = hist_by_code[code]
            new_grade(s, h['id'], code, term, score, COURSE_TEACHER[code])

    # 补考样例：20220001 程序设计基础 52 → 补考 68，档案 64，绩点 1
    for g in grade_dicts:
        if g['student_id'] == 1 and g['course_id'] == COURSE_ID['CS101'] and g['record_type'] == 'NORMAL':
            g['is_effective'] = 0
    mg = new_grade(1, hist_by_code['CS101']['id'], 'CS101', 1, 68, COURSE_TEACHER['CS101'],
                   record_type='MAKEUP', attempt=1, effective=1, archive='64.00',
                   remark='补考及格，档案成绩 64，绩点记 1')
    mg['gp'] = '1.00'   # 补考及格绩点统一记 gpa.makeup.point=1
    # 重修样例：20220002 数据结构 48 → 2024-2025-1 重修 75
    for g in grade_dicts:
        if g['student_id'] == 2 and g['course_id'] == COURSE_ID['CS201'] and g['record_type'] == 'NORMAL':
            g['is_effective'] = 0
    new_grade(2, 21, 'CS201', 5, 75, COURSE_TEACHER['CS201'], record_type='RETAKE', attempt=2,
              archive='75.00', remark='重修成绩，档案取最高')
    # 刷分样例：20220003 高等数学（上）78 → 2024-2025-1 刷分 92
    for g in grade_dicts:
        if g['student_id'] == 3 and g['course_id'] == COURSE_ID['MA101'] and g['record_type'] == 'NORMAL':
            g['is_effective'] = 0
    new_grade(3, 22, 'MA101', 5, 92, COURSE_TEACHER['MA101'], record_type='SCORE_RETAKE', attempt=2,
              archive='92.00', remark='刷分成绩，档案取最高')

    def eff_rows(student, terms=None):
        return [g for g in grade_dicts if g['student_id'] == student and g['is_effective']
                and (terms is None or g['term_id'] in terms)]

    def gpa_of(rows):
        cr = gp = 0.0
        for g in rows:
            if g['mode'] == 'TWO_LEVEL':
                continue
            c = float(g['credit'])
            cr += c
            gp += float(g['gp']) * c
        return (gp / cr if cr else 0.0), cr

    def fail_stats(rows):
        total = sum(float(g['credit']) for g in rows)
        failed = sum(float(g['credit']) for g in rows if not g['is_pass'])
        return total, failed

    # ---------- 预警 ----------
    w1 = eff_rows(59, (6,))
    w1_gpa, w1_cr = gpa_of(w1)
    w1_total, w1_failed = fail_stats(w1)
    w2 = eff_rows(58, (5, 6))
    w2_gpa, _ = gpa_of(w2)
    w2_total, w2_failed = fail_stats(w2)
    w3 = eff_rows(60, (3, 4, 5, 6))
    w3_gpa, _ = gpa_of(w3)
    w3_total, w3_failed = fail_stats(w3)
    assert w1_gpa < 1.5 and w1_cr > 0
    assert w2_failed > w2_total * 0.5
    assert w3_failed >= w3_total * 0.25

    L += section('8. 学业预警 warn_batch / warn_record（学期 GPA、学年不及格、两学年累计各 1 条）')
    snap1 = '{"warning.semester_gpa.threshold": 1.5}'
    snap2 = '{"warning.year_fail.ratio": 0.5}'
    snap3 = '{"warning.two_year_fail.ratio": 0.25}'
    L += insert_stmt('warn_batch', ['id', 'batch_no', 'term_id', 'academic_year', 'batch_type', 'start_time',
                                    'end_time', 'status', 'rule_snapshot', 'total_students', 'warning_count',
                                    'operator_id', 'remark'],
                     [(1, 'WB20250710001', 6, '2024-2025', 'SEMESTER', '2025-07-10 08:00:00',
                       '2025-07-10 08:05:00', 'FINISHED', snap1, 60, 1, 2, '学期 GPA 预警'),
                      (2, 'WB20250710002', 6, '2024-2025', 'YEAR', '2025-07-10 08:10:00',
                       '2025-07-10 08:15:00', 'FINISHED', snap2, 60, 1, 2, '学年不及格学分预警'),
                      (3, 'WB20250710003', 6, '2023-2025', 'TWO_YEAR', '2025-07-10 08:20:00',
                       '2025-07-10 08:25:00', 'FINISHED', snap3, 60, 1, 2, '两学年累计不及格预警')])
    L += insert_stmt('warn_record', ['batch_id', 'student_id', 'warn_type', 'level', 'term_id', 'academic_year',
                                     'gpa', 'failed_credits', 'total_credits', 'ratio', 'threshold_snapshot',
                                     'status', 'handle_remark', 'remark'],
                     [(1, 59, 'SCORE_WARNING', 'SEMESTER', 6, '2024-2025', dec2(w1_gpa), dec1(w1_failed),
                       dec1(w1_total), dec4(w1_failed / w1_total), snap1, 'ACTIVE', None, '学期 GPA %.2f < 1.5' % w1_gpa),
                      (2, 58, 'ACADEMIC_CRISIS', 'YEAR', 6, '2024-2025', dec2(w2_gpa), dec1(w2_failed),
                       dec1(w2_total), dec4(w2_failed / w2_total), snap2, 'ACTIVE', None,
                       '学年不及格学分超过修读总学分 1/2'),
                      (3, 60, 'ACADEMIC_CRISIS', 'TWO_YEAR', 6, '2023-2025', dec2(w3_gpa), dec1(w3_failed),
                       dec1(w3_total), dec4(w3_failed / w3_total), snap3, 'ACTIVE', None,
                       '两学年累计不及格学分达到总学分 1/4')])

    # ---------- 成绩入库 ----------
    grows = []
    for i, g in enumerate(grade_dicts):
        grows.append((i + 1, g['student_id'], g['class_id'], g['course_id'], g['term_id'], g['usual'],
                      g['midterm'], g['experiment'], g['final'], g['total'], g['gp'], g['credit'], g['mode'],
                      g['level'], g['is_pass'], g['exam_status'], g['midterm_absent'], g['record_type'],
                      g['attempt_no'], g['archive_score'], g['archive_remark'], g['status'],
                      g['submit_batch_id'], g['teacher_id'], g['submitted_time'], g['audit_time'],
                      g['is_effective'], g['version'], g['remark']))
    L += insert_stmt('grade_record', ['id', 'student_id', 'class_id', 'course_id', 'term_id', 'usual_score',
                                      'midterm_score', 'experiment_score', 'final_score', 'total_score',
                                      'grade_point', 'credit', 'score_mode', 'level_result', 'is_pass',
                                      'exam_status', 'midterm_absent', 'record_type', 'attempt_no',
                                      'archive_score', 'archive_remark', 'status', 'submit_batch_id',
                                      'teacher_id', 'submitted_time', 'audit_time', 'is_effective',
                                      'version', 'remark'], grows, chunk=150)

    # 控制台自查信息
    print('[03] 教学班 %d 个（当前学期 %d 个）' % (len(tc_rows), len(cur)))
    print('[03] 选课记录 %d 条：SELECTED %d / WITHDRAWN %d / WAITLIST %d' % (
        len(sel_rows), sum(1 for m in sel_meta if m['status'] == 'SELECTED'),
        sum(1 for m in sel_meta if m['status'] == 'WITHDRAWN'),
        sum(1 for m in sel_meta if m['status'] == 'WAITLIST')))
    print('[03] 当前学期各班 selected_count: %s' % sorted(scount.items()))
    print('[03] 成绩记录 %d 条；W1 gpa=%.2f(%.1f/%.1f) W2 %.1f/%.1f W3 %.1f/%.1f' % (
        len(grows), w1_gpa, w1_failed, w1_total, w2_failed, w2_total, w3_failed, w3_total))
    print('[03] 预警：学期 GPA<1.5 / 学年不及格>1/2 / 两学年累计>=1/4 各 1 条')
    return L


def main():
    assert 44 <= len(COURSES) <= 48, len(COURSES)
    assert abs(sum(c[3] for c in COURSES) - TOTAL_CREDIT) < 1e-6
    assert sum(c[3] for c in COURSES if c[2] == 8) == 8.0
    l2 = build_02()
    l3 = build_03()
    for path, lines in ((OUT02, l2), (OUT03, l3)):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'w', encoding='utf-8', newline='\n') as f:
            f.write('\n'.join(lines) + '\n')
        print('[OK] %s  %d 行' % (path, len(lines)))
    print('[02] 课程 %d 门，学分合计 %.1f' % (len(COURSES), sum(c[3] for c in COURSES)))
    print('[02] 学生 60 人；教师 20 人；规则参数 %d 个键' % len(RULES))


if __name__ == '__main__':
    main()