/**
 * 模块 3 页面共用的展示文案与周次工具。
 * 状态值以后端枚举为准（docs/12 第 4 节），这里只做 UI 映射，不参与业务判断。
 */

export type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export interface StatusMeta {
  label: string
  type: TagType
}

function meta(label: string, type: TagType): StatusMeta {
  return { label, type }
}

const PLAN_STATUS: Record<string, StatusMeta> = {
  DRAFT: meta('草稿', 'info'),
  SUBMITTED: meta('待审核', 'warning'),
  APPROVED: meta('已通过', 'success'),
  CANCELED: meta('已取消', 'danger')
}

const CLASS_STATUS: Record<string, StatusMeta> = {
  OPEN: meta('开放中', 'success'),
  CLOSED: meta('已停班', 'info'),
  CANCELED: meta('已取消', 'danger')
}

const CLASS_TYPE: Record<string, StatusMeta> = {
  NORMAL: meta('普通班', 'primary'),
  RETAKE: meta('重修班', 'warning'),
  MINOR: meta('辅修班', 'success'),
  MICRO: meta('微专业', 'info'),
  ENGLISH_REPLACE: meta('英语替换', 'info')
}

const TEACHER_ROLE: Record<string, StatusMeta> = {
  MAIN: meta('主讲', 'primary'),
  ASSISTANT: meta('助教', 'info'),
  LAB: meta('实验', 'warning')
}

const SCOPE_TYPE: Record<string, StatusMeta> = {
  CLASS: meta('行政班', 'primary'),
  MAJOR: meta('专业', 'success'),
  DIRECTION: meta('专业方向', 'info'),
  GRADE: meta('年级', 'info'),
  STUDENT: meta('学生个人', 'warning')
}

const SCHEDULE_TYPE: Record<string, StatusMeta> = {
  THEORY: meta('理论课', 'primary'),
  LAB: meta('实验课', 'warning'),
  EXAM: meta('考试', 'danger')
}

const PUBLISH_STATUS: Record<string, StatusMeta> = {
  DRAFT: meta('未发布', 'warning'),
  PUBLISHED: meta('已发布', 'success')
}

const ADJUST_TYPE: Record<string, StatusMeta> = {
  CHANGE_TIME: meta('调课（改时间）', 'primary'),
  CHANGE_ROOM: meta('调课（改教室）', 'primary'),
  CHANGE_TEACHER: meta('调课（换教师）', 'warning'),
  SUSPEND: meta('停课', 'danger')
}

const APPLY_STATUS: Record<string, StatusMeta> = {
  PENDING: meta('待审批', 'warning'),
  APPROVED: meta('已通过', 'success'),
  REJECTED: meta('已驳回', 'danger'),
  WITHDRAWN: meta('已撤回', 'info'),
  FINISHED: meta('已完成', 'info')
}

const CONFLICT_TYPE: Record<string, StatusMeta> = {
  TEACHER: meta('教师冲突', 'danger'),
  ADMIN_CLASS: meta('行政班冲突', 'danger'),
  MAJOR_SCOPE: meta('专业范围冲突', 'danger'),
  CLASSROOM: meta('教室冲突', 'warning'),
  BORROW: meta('教室借用冲突', 'warning'),
  CAPACITY: meta('容量不足', 'warning'),
  ROOM_TYPE: meta('教室类型不符', 'warning'),
  UNKNOWN: meta('冲突', 'danger')
}

const OCCUPY_TYPE: Record<string, StatusMeta> = {
  COURSE: meta('排课占用', 'primary'),
  BORROW: meta('教室借用', 'warning'),
  EXAM: meta('考试占用', 'danger')
}

function lookup(map: Record<string, StatusMeta>, value: string | undefined, fallback = '未知'): StatusMeta {
  if (!value) return meta(fallback, 'info')
  return map[value] ?? meta(value, 'info')
}

export const planStatus = (value?: string): StatusMeta => lookup(PLAN_STATUS, value, '草稿')
export const classStatus = (value?: string): StatusMeta => lookup(CLASS_STATUS, value)
export const classType = (value?: string): StatusMeta => lookup(CLASS_TYPE, value)
export const teacherRole = (value?: string): StatusMeta => lookup(TEACHER_ROLE, value)
export const scopeType = (value?: string): StatusMeta => lookup(SCOPE_TYPE, value)
export const scheduleType = (value?: string): StatusMeta => lookup(SCHEDULE_TYPE, value)
export const publishStatus = (value?: string): StatusMeta => lookup(PUBLISH_STATUS, value)
export const adjustType = (value?: string): StatusMeta => lookup(ADJUST_TYPE, value)
export const applyStatus = (value?: string): StatusMeta => lookup(APPLY_STATUS, value, '待审批')
export const conflictType = (value?: string): StatusMeta => lookup(CONFLICT_TYPE, value)
export const occupyType = (value?: string): StatusMeta => lookup(OCCUPY_TYPE, value)

export const WEEKDAY_LABELS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'] as const

export const WEEK_PATTERN_OPTIONS = [
  { value: 'ALL', label: '全周' },
  { value: 'ODD', label: '单周' },
  { value: 'EVEN', label: '双周' },
  { value: 'CUSTOM', label: '自定义区间' }
] as const

export const ADJUST_TYPE_OPTIONS = [
  { value: 'CHANGE_TIME', label: '调课（改时间）' },
  { value: 'CHANGE_ROOM', label: '调课（改教室）' },
  { value: 'CHANGE_TEACHER', label: '调课（换教师）' },
  { value: 'SUSPEND', label: '停课' }
] as const

export const CLASS_TYPE_OPTIONS = [
  { value: 'NORMAL', label: '普通班' },
  { value: 'RETAKE', label: '重修班' },
  { value: 'MINOR', label: '辅修班' },
  { value: 'MICRO', label: '微专业' },
  { value: 'ENGLISH_REPLACE', label: '英语替换' }
] as const

export const TEACHER_ROLE_OPTIONS = [
  { value: 'MAIN', label: '主讲' },
  { value: 'ASSISTANT', label: '助教' },
  { value: 'LAB', label: '实验' }
] as const

export const SCOPE_TYPE_OPTIONS = [
  { value: 'CLASS', label: '行政班' },
  { value: 'MAJOR', label: '专业' },
  { value: 'DIRECTION', label: '专业方向' },
  { value: 'GRADE', label: '年级' },
  { value: 'STUDENT', label: '学生个人' }
] as const

export const SCHEDULE_TYPE_OPTIONS = [
  { value: 'THEORY', label: '理论课' },
  { value: 'LAB', label: '实验课' },
  { value: 'EXAM', label: '考试' }
] as const

/** 周次模式与起止周组合成展示文案，如「1-16周 单周」。 */
export function weekText(weekStart?: number, weekEnd?: number, pattern?: string): string {
  const start = weekStart ?? 1
  const end = weekEnd ?? start
  const range = `${start}-${end}周`
  if (pattern === 'ODD') return `${range} 单周`
  if (pattern === 'EVEN') return `${range} 双周`
  if (!pattern || pattern === 'ALL') return range
  return `${range} ${pattern}`
}

/** 解析周次模式为 1..maxWeek 的布尔数组（与后端 TeachingSupport 的周次位图口径一致）。 */
export function parseWeekPattern(pattern: string | undefined, weekStart: number, weekEnd: number, maxWeek = 30): boolean[] {
  const weeks = new Array<boolean>(Math.max(maxWeek, 1)).fill(false)
  const start = Math.max(1, weekStart || 1)
  const end = Math.min(Math.max(start, weekEnd || start), maxWeek)
  const mode = (pattern || 'ALL').trim().toUpperCase()
  const setRange = (from: number, to: number): void => {
    for (let week = Math.max(1, from); week <= Math.min(to, maxWeek); week += 1) weeks[week - 1] = true
  }
  if (mode === 'ODD') {
    for (let week = start; week <= end; week += 1) if (week % 2 === 1) weeks[week - 1] = true
  } else if (mode === 'EVEN') {
    for (let week = start; week <= end; week += 1) if (week % 2 === 0) weeks[week - 1] = true
  } else if (mode === 'ALL') {
    setRange(start, end)
  } else {
    // 形如 "1-8,10-16" 的自定义周次。
    for (const segment of mode.split(',')) {
      const trimmed = segment.trim()
      if (!trimmed) continue
      const dash = trimmed.split('-')
      if (dash.length === 2) {
        const from = Number(dash[0])
        const to = Number(dash[1])
        if (Number.isFinite(from) && Number.isFinite(to)) setRange(from, to)
      } else {
        const single = Number(trimmed)
        if (Number.isFinite(single)) setRange(single, single)
      }
    }
  }
  return weeks
}

/** 判断某周是否命中周次模式。 */
export function weekMatches(
  pattern: string | undefined,
  weekStart: number,
  weekEnd: number,
  week: number
): boolean {
  const weeks = parseWeekPattern(pattern, weekStart, weekEnd, Math.max(week, 1))
  return Boolean(weeks[week - 1])
}

/** 日期时间展示（空值显示 -）。 */
export function formatDateTime(value?: string | null): string {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 19)
}

/** 安全解析 JSON 字符串（old_snapshot 等）。 */
export function safeParseJson<T>(value: string | undefined): T | null {
  if (!value) return null
  try {
    return JSON.parse(value) as T
  } catch {
    return null
  }
}