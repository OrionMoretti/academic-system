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

/** 取映射值，缺失时回退原编码，避免页面出现空白。 */
export function labelOf(labels: Record<string, string>, value?: string | null): string {
  if (!value) return '—'
  return labels[value] ?? value
}