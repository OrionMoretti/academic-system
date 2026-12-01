/**
 * 模块 8「微专业与辅修」枚举中文标签。
 *
 * 与后端 minor_program / minor_apply / app_extend_study / enroll_selection 的
 * 状态码一一对应，页面统一通过这里取 el-tag 文案与颜色，不散落硬编码。
 */
export type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export interface StatusMeta {
  label: string
  type: TagType
}

interface Option {
  value: string
  label: string
}

function meta(label: string, type: TagType): StatusMeta {
  return { label, type }
}

function lookup(map: Record<string, StatusMeta>, value?: string | null, fallback = '未知'): StatusMeta {
  if (!value) return meta(fallback, 'info')
  return map[value] ?? meta(fallback, 'info')
}

// ---------------------------------------------------------------------------
// 项目类型：MINOR_DEGREE 辅修学位 / MINOR_MAJOR 辅修专业 / MICRO 微专业
// ---------------------------------------------------------------------------

const programTypeMap: Record<string, StatusMeta> = {
  MINOR_DEGREE: meta('辅修学位', 'primary'),
  MINOR_MAJOR: meta('辅修专业', 'success'),
  // 演示数据/兼容旧数据使用 MINOR 表示辅修专业
  MINOR: meta('辅修专业', 'success'),
  MICRO: meta('微专业', 'warning')
}

export const MINOR_PROGRAM_TYPE_OPTIONS: readonly Option[] = [
  { value: 'MINOR_DEGREE', label: '辅修学位' },
  { value: 'MINOR_MAJOR', label: '辅修专业' },
  { value: 'MICRO', label: '微专业' }
]

export const minorProgramType = (value?: string | null): StatusMeta =>
  lookup(programTypeMap, value)

// ---------------------------------------------------------------------------
// 项目状态：DRAFT / PUBLISHED / CLOSED
// ---------------------------------------------------------------------------

const programStatusMap: Record<string, StatusMeta> = {
  DRAFT: meta('草稿', 'info'),
  PUBLISHED: meta('已发布', 'success'),
  CLOSED: meta('已关闭', 'warning')
}

export const MINOR_PROGRAM_STATUS_OPTIONS: readonly Option[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'CLOSED', label: '已关闭' }
]

export const minorProgramStatus = (value?: string | null): StatusMeta =>
  lookup(programStatusMap, value, '草稿')

// ---------------------------------------------------------------------------
// 申请状态：PENDING / APPROVED / REJECTED / WITHDRAWN
// ---------------------------------------------------------------------------

const applyStatusMap: Record<string, StatusMeta> = {
  PENDING: meta('待审核', 'warning'),
  APPROVED: meta('已通过', 'success'),
  REJECTED: meta('已驳回', 'danger'),
  WITHDRAWN: meta('已撤回', 'info')
}

export const MINOR_APPLY_STATUS_OPTIONS: readonly Option[] = [
  { value: 'PENDING', label: '待审核' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'WITHDRAWN', label: '已撤回' }
]

export const minorApplyStatus = (value?: string | null): StatusMeta =>
  lookup(applyStatusMap, value, '待审核')

// ---------------------------------------------------------------------------
// 延长申请状态（语义与申请状态一致，文案按审批口径）
// ---------------------------------------------------------------------------

const extendStatusMap: Record<string, StatusMeta> = {
  PENDING: meta('待审批', 'warning'),
  APPROVED: meta('已通过', 'success'),
  REJECTED: meta('已驳回', 'danger'),
  WITHDRAWN: meta('已撤回', 'info')
}

export const MINOR_EXTEND_STATUS_OPTIONS: readonly Option[] = [
  { value: 'PENDING', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'WITHDRAWN', label: '已撤回' }
]

export const minorExtendStatus = (value?: string | null): StatusMeta =>
  lookup(extendStatusMap, value, '待审批')

// ---------------------------------------------------------------------------
// 课程修读状态：PASSED / STUDYING / FAILED / NOT_STARTED
// ---------------------------------------------------------------------------

const courseStatusMap: Record<string, StatusMeta> = {
  PASSED: meta('已通过', 'success'),
  STUDYING: meta('修读中', 'primary'),
  FAILED: meta('未通过', 'danger'),
  NOT_STARTED: meta('未开始', 'info')
}

export const MINOR_COURSE_STATUS_OPTIONS: readonly Option[] = [
  { value: 'PASSED', label: '已通过' },
  { value: 'STUDYING', label: '修读中' },
  { value: 'FAILED', label: '未通过' },
  { value: 'NOT_STARTED', label: '未开始' }
]

export const minorCourseStatus = (value?: string | null): StatusMeta =>
  lookup(courseStatusMap, value, '未开始')

// ---------------------------------------------------------------------------
// 选课状态：SELECTED / WITHDRAWN
// ---------------------------------------------------------------------------

const selectionStatusMap: Record<string, StatusMeta> = {
  SELECTED: meta('已选', 'success'),
  WITHDRAWN: meta('已退选', 'info')
}

export const minorSelectionStatus = (value?: string | null): StatusMeta =>
  lookup(selectionStatusMap, value, '已选')

// ---------------------------------------------------------------------------
// 考核方式：EXAM 考试 / CHECK 考查 / PROCESS 过程考核
// ---------------------------------------------------------------------------

const assessTypeMap: Record<string, StatusMeta> = {
  EXAM: meta('考试', 'primary'),
  CHECK: meta('考查', 'success'),
  PROCESS: meta('过程考核', 'warning'),
  OTHER: meta('其他', 'info')
}

export const ASSESS_TYPE_OPTIONS: readonly Option[] = [
  { value: 'EXAM', label: '考试' },
  { value: 'CHECK', label: '考查' },
  { value: 'PROCESS', label: '过程考核' },
  { value: 'OTHER', label: '其他' }
]

export const assessTypeLabel = (value?: string | null): StatusMeta =>
  lookup(assessTypeMap, value, value || '未设置')

// ---------------------------------------------------------------------------
// 学期序号展示
// ---------------------------------------------------------------------------

/** 项目课程学期序号 `1` → `第 1 学期`；空值返回 `-`。 */
export function termNoText(value?: number | string | null): string {
  if (value === null || value === undefined || value === '') return '-'
  return `第 ${value} 学期`
}

/** 学分展示：保留后端原样字符串，空值返回 `-`。 */
export function creditText(value?: number | string | null): string {
  if (value === null || value === undefined || value === '') return '-'
  return `${value} 学分`
}