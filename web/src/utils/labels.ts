/** 前端展示用枚举中文映射：后端返回稳定英文编码，页面统一在这里翻译。 */

/** 学习形式。 */
export const STUDY_FORM_LABELS: Record<string, string> = {
  FULL_TIME: '全日制',
  PART_TIME: '非全日制'
}

/** 学籍状态。 */
export const STUDENT_STATUS_LABELS: Record<string, string> = {
  ENROLLED: '在籍',
  SUSPENDED: '休学',
  RETAINED: '保留学籍',
  WITHDRAWN: '退学',
  GRADUATED: '毕业',
  COMPLETED: '结业'
}

/** 考核方式。 */
export const ASSESS_TYPE_LABELS: Record<string, string> = {
  EXAM: '考试',
  CHECK: '考查'
}

/** 培养方案中课程的修读属性。 */
export const COURSE_ATTR_LABELS: Record<string, string> = {
  REQUIRED: '必修',
  ELECTIVE: '选修',
  LIMITED_ELECTIVE: '限选'
}

/** 课程类型（培养方案中的课程属性）。 */
export const COURSE_TYPE_LABELS: Record<string, string> = {
  THEORY: '理论课',
  PRACTICE: '实践课',
  EXPERIMENT: '实验课',
  THESIS: '毕业设计'
}

/** 教学班类型。 */
export const CLASS_TYPE_LABELS: Record<string, string> = {
  NORMAL: '普通班',
  RETAKE: '重修班'
}

/** 教师类型。 */
export const TEACHER_TYPE_LABELS: Record<string, string> = {
  FULL_TIME: '专任教师',
  PART_TIME: '兼职教师',
  EXTERNAL: '外聘教师'
}

/** 课程类别属性。 */
export const CATEGORY_TYPE_LABELS: Record<string, string> = {
  GENERAL_REQUIRED: '通识必修',
  DISCIPLINE_REQUIRED: '学科基础必修',
  MAJOR_REQUIRED: '专业方向必修',
  ELECTIVE: '选修',
  PRACTICE: '实践环节',
  THESIS: '毕业设计'
}

/** 教师在教学班中的角色。 */
export const TEACHER_ROLE_LABELS: Record<string, string> = {
  MAIN: '主讲',
  ASSISTANT: '助教'
}

/** 培养方案状态（模块 2）。 */
export const PLAN_STATUS_LABELS: Record<string, string> = {
  DRAFT: '草稿',
  PUBLISHED: '已发布',
  ARCHIVED: '已归档'
}

/** 培养方案状态对应的 Element Plus 标签色。 */
export const PLAN_STATUS_TAG_TYPES: Record<string, 'info' | 'success' | 'warning' | 'danger'> = {
  DRAFT: 'info',
  PUBLISHED: 'success',
  ARCHIVED: 'warning'
}

/** 校历日期类型：后端生成校历时写 WORKDAY/WEEKEND，DDL 注释为 TEACHING/HOLIDAY/EXAM/ADJUST，这里统一映射。 */
export const DAY_TYPE_LABELS: Record<string, string> = {
  WORKDAY: '教学日',
  TEACHING: '教学日',
  WEEKEND: '周末',
  HOLIDAY: '假期',
  EXAM: '考试',
  ADJUST: '调休'
}

/** 校历日期类型可选项（教学 / 考试 / 假期 / 调休 + 周末）。 */
export const DAY_TYPE_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'WORKDAY', label: '教学日' },
  { value: 'WEEKEND', label: '周末' },
  { value: 'HOLIDAY', label: '假期' },
  { value: 'EXAM', label: '考试' },
  { value: 'ADJUST', label: '调休' }
]

/** 组织机构类型。 */
export const DEPT_TYPE_LABELS: Record<string, string> = {
  COLLEGE: '学院',
  DEPARTMENT: '系/教研室',
  ADMIN: '行政管理部门',
  OTHER: '其他'
}

/** 学科门类。 */
export const DISCIPLINE_TYPE_LABELS: Record<string, string> = {
  ENGINEERING: '工学',
  ECONOMICS: '经济学',
  ARTS: '艺术学',
  MANAGEMENT: '管理学',
  SCIENCE: '理学',
  OTHER: '其他'
}

/** 教室类型。 */
export const ROOM_TYPE_LABELS: Record<string, string> = {
  NORMAL: '普通教室',
  MULTIMEDIA: '多媒体教室',
  LAB: '实验室',
  COMPUTER: '机房'
}

/** 成绩记分方式。 */
export const SCORE_MODE_LABELS: Record<string, string> = {
  HUNDRED: '百分制',
  FIVE_LEVEL: '五级制',
  TWO_LEVEL: '两级制'
}

/** 时间片类型。 */
export const SLOT_TYPE_LABELS: Record<string, string> = {
  THEORY: '理论课',
  EXPERIMENT: '实验课',
  EVENING: '晚间'
}

/** 性别。 */
export const GENDER_LABELS: Record<string, string> = {
  '1': '男',
  '2': '女'
}

/** 星期（1=周一）。 */
export const WEEKDAY_LABELS: Record<string, string> = {
  '1': '周一',
  '2': '周二',
  '3': '周三',
  '4': '周四',
  '5': '周五',
  '6': '周六',
  '7': '周日'
}

/** 取映射值，缺失时回退原编码，避免页面出现空白。 */
export function labelOf(labels: Record<string, string>, value?: string | null): string {
  if (!value) return '—'
  return labels[value] ?? value
}