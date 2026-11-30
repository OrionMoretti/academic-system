/**
 * 模块 5「成绩与评教」展示字典。
 * 状态值以后端枚举为准，这里只做 UI 文案与标签色映射，不参与业务判断。
 */

export type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export interface StatusMeta {
  label: string
  type: TagType
}

function meta(label: string, type: TagType): StatusMeta {
  return { label, type }
}

function lookup(map: Record<string, StatusMeta>, value: string | null | undefined, fallback = '未知'): StatusMeta {
  if (!value) return meta(fallback, 'info')
  return map[value] ?? meta(value, 'info')
}

// ---------------------------------------------------------------------------
// 成绩状态
// ---------------------------------------------------------------------------

const GRADE_STATUS: Record<string, StatusMeta> = {
  DRAFT: meta('草稿', 'info'),
  SUBMITTED: meta('已提交', 'warning'),
  DEPT_AUDITED: meta('系部已审', 'primary'),
  PUBLISHED: meta('已发布', 'success'),
  REJECTED: meta('已驳回', 'danger')
}

const BATCH_STATUS: Record<string, StatusMeta> = {
  SUBMITTED: meta('待系部初审', 'warning'),
  DEPT_APPROVED: meta('待教务复审', 'primary'),
  ACADEMIC_APPROVED: meta('已通过', 'success'),
  REJECTED: meta('已驳回', 'danger')
}

const CHANGE_STATUS: Record<string, StatusMeta> = {
  PENDING: meta('待系部初审', 'warning'),
  DEPT_APPROVED: meta('待教务复审', 'primary'),
  APPROVED: meta('已通过', 'success'),
  REJECTED: meta('已驳回', 'danger'),
  WITHDRAWN: meta('已撤回', 'info')
}

const EVAL_TASK_STATUS: Record<string, StatusMeta> = {
  DRAFT: meta('草稿', 'info'),
  PUBLISHED: meta('已发布', 'primary'),
  RUNNING: meta('进行中', 'success'),
  CLOSED: meta('已关闭', 'warning')
}

const EVAL_CLASS_STATUS: Record<string, StatusMeta> = {
  PENDING: meta('待评', 'warning'),
  EVALUATED: meta('已评', 'success'),
  FINISHED: meta('已完成', 'success'),
  CLOSED: meta('已关闭', 'info')
}

export const gradeStatusMeta = (value?: string | null): StatusMeta => lookup(GRADE_STATUS, value, '草稿')
export const batchStatusMeta = (value?: string | null): StatusMeta => lookup(BATCH_STATUS, value)
export const changeStatusMeta = (value?: string | null): StatusMeta => lookup(CHANGE_STATUS, value, '待审核')
export const evalTaskStatusMeta = (value?: string | null): StatusMeta => lookup(EVAL_TASK_STATUS, value, '草稿')
export const evalClassStatusMeta = (value?: string | null): StatusMeta => lookup(EVAL_CLASS_STATUS, value)

export const GRADE_STATUS_OPTIONS = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'SUBMITTED', label: '已提交' },
  { value: 'DEPT_AUDITED', label: '系部已审' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'REJECTED', label: '已驳回' }
]

// ---------------------------------------------------------------------------
// 成绩类型
// ---------------------------------------------------------------------------

export const SCORE_MODE_LABELS: Record<string, string> = {
  HUNDRED: '百分制',
  PERCENTAGE: '百分制',
  PERCENT: '百分制',
  FIVE_LEVEL: '五级制',
  TWO_LEVEL: '两级制'
}

export function scoreModeLabel(value?: string | null): string {
  if (!value) return '—'
  return SCORE_MODE_LABELS[value] ?? value
}

export const COMPONENT_TYPE_LABELS: Record<string, string> = {
  USUAL: '平时成绩',
  MIDTERM: '半期成绩',
  EXPERIMENT: '实验成绩',
  FINAL: '期末成绩'
}

export function componentTypeLabel(value?: string | null): string {
  if (!value) return '—'
  return COMPONENT_TYPE_LABELS[value] ?? value
}

export const COMPONENT_OPTIONS = Object.entries(COMPONENT_TYPE_LABELS).map(([value, label]) => ({
  value,
  label
}))

const LEVEL_LABELS: Record<string, string> = {
  EXCELLENT: '优秀',
  GOOD: '良好',
  MEDIUM: '中等',
  PASS: '及格',
  FAIL: '不及格',
  QUALIFIED: '合格',
  UNQUALIFIED: '不合格'
}

export function levelLabel(value?: string | null): string {
  if (!value) return '—'
  return LEVEL_LABELS[value] ?? value
}

export const FIVE_LEVEL_OPTIONS = [
  { value: 'EXCELLENT', label: '优秀' },
  { value: 'GOOD', label: '良好' },
  { value: 'MEDIUM', label: '中等' },
  { value: 'PASS', label: '及格' },
  { value: 'FAIL', label: '不及格' }
]

export const TWO_LEVEL_OPTIONS = [
  { value: 'QUALIFIED', label: '合格' },
  { value: 'UNQUALIFIED', label: '不合格' }
]

export function levelOptions(scoreMode?: string | null): Array<{ value: string; label: string }> {
  if (scoreMode === 'FIVE_LEVEL') return FIVE_LEVEL_OPTIONS
  if (scoreMode === 'TWO_LEVEL') return TWO_LEVEL_OPTIONS
  return []
}

export const RECORD_TYPE_LABELS: Record<string, string> = {
  NORMAL: '正常',
  MAKEUP: '补考',
  DELAYED: '缓考',
  RETAKE: '重修',
  SCORE_RETAKE: '刷分'
}

export function recordTypeLabel(value?: string | null): string {
  if (!value) return '—'
  return RECORD_TYPE_LABELS[value] ?? value
}

export const EXAM_STATUS_LABELS: Record<string, string> = {
  NORMAL: '正常',
  ABSENT: '缺考',
  DELAYED: '缓考',
  CHEAT: '作弊',
  EXEMPT: '免修'
}

export function examStatusLabel(value?: string | null): string {
  if (!value) return '—'
  return EXAM_STATUS_LABELS[value] ?? value
}

export const EXAM_STATUS_OPTIONS = [
  { value: 'NORMAL', label: '正常' },
  { value: 'ABSENT', label: '缺考' },
  { value: 'DELAYED', label: '缓考' },
  { value: 'CHEAT', label: '作弊' },
  { value: 'EXEMPT', label: '免修' }
]

export function passText(value: boolean | number | null | undefined): string {
  if (value === null || value === undefined) return '—'
  return Number(value) === 1 ? '通过' : '未通过'
}

// ---------------------------------------------------------------------------
// 评教
// ---------------------------------------------------------------------------

export const EVAL_TASK_TYPE_LABELS: Record<string, string> = {
  MIDTERM: '课程期中评议',
  TEACHING_AWARD: '课堂教学优秀奖评议'
}

export function evalTaskTypeLabel(value?: string | null): string {
  if (!value) return '—'
  return EVAL_TASK_TYPE_LABELS[value] ?? value
}

export const EVAL_TASK_TYPE_OPTIONS = Object.entries(EVAL_TASK_TYPE_LABELS).map(([value, label]) => ({
  value,
  label
}))

export const QUESTION_TYPE_LABELS: Record<string, string> = {
  RATING: '星级评分',
  SCORE: '百分制评分',
  SINGLE: '单选评分',
  TEXT: '主观建议'
}

export function questionTypeLabel(value?: string | null): string {
  if (!value) return '—'
  return QUESTION_TYPE_LABELS[value] ?? value
}

export const QUESTION_TYPE_OPTIONS = [
  { value: 'RATING', label: '星级评分（1-满分）' },
  { value: 'SCORE', label: '分值评分（0-满分）' },
  { value: 'SINGLE', label: '单选评分（按分值选择）' },
  { value: 'TEXT', label: '主观建议（不评分）' }
]

// ---------------------------------------------------------------------------
// 数值格式化
// ---------------------------------------------------------------------------

export function formatScore(value: string | number | null | undefined, digits = 2): string {
  if (value === null || value === undefined || value === '') return '—'
  const num = Number(value)
  if (Number.isNaN(num)) return String(value)
  return num.toFixed(digits)
}

/** 压缩尾随 0：60.00 -> 60，86.50 -> 86.5。 */
export function trimScore(value: string | number | null | undefined, digits = 2): string {
  if (value === null || value === undefined || value === '') return '—'
  const num = Number(value)
  if (Number.isNaN(num)) return String(value)
  return String(Number(num.toFixed(digits)))
}

/** 比率（0-1）转百分比文本。 */
export function formatRate(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === '') return '—'
  const num = Number(value)
  if (Number.isNaN(num)) return String(value)
  return `${(num * 100).toFixed(1)}%`
}

export function formatPercent(numerator: number, denominator: number): string {
  if (!denominator) return '—'
  return `${((numerator / denominator) * 100).toFixed(1)}%`
}

export function formatDateTimeText(value?: string | null): string {
  if (!value) return '—'
  return value.replace('T', ' ').slice(0, 19)
}