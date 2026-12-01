/**
 * 模块 8「微专业与辅修」接口封装。
 *
 * 后端约定（jwc-academic / MinorController，基址 /api）：
 * - 统一 Result{code,message,data}，http.ts 已解包 Result，这里只处理 data；
 * - 分页返回 { records, total, pageNum, pageSize }，total/pageNum/pageSize 为字符串；
 * - ID / 学分 / 绩点在响应中为字符串（BigDecimal 带小数），前端按 string 保存；
 * - 请求体中的 Long/Integer 字段需要发 JSON 数字，统一走 toWire 转换；
 * - 延长申请「我的」接口返回原生 snake_case 行，其余为 camelCase，统一 normalize。
 */
import { request } from './http'
import type { PageResult } from './base'

// ---------------------------------------------------------------------------
// 枚举类型
// ---------------------------------------------------------------------------

export type MinorProgramType = 'MINOR_DEGREE' | 'MINOR_MAJOR' | 'MICRO'
export type MinorProgramStatus = 'DRAFT' | 'PUBLISHED' | 'CLOSED'
export type MinorApplyStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
export type MinorExtendStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
export type MinorCourseStatus = 'PASSED' | 'STUDYING' | 'FAILED' | 'NOT_STARTED'
export type MinorSelectionStatus = 'SELECTED' | 'WITHDRAWN'

// ---------------------------------------------------------------------------
// 数据类型
// ---------------------------------------------------------------------------

/** 项目列表 / 详情行（详情多一个 courses 数组）。 */
export interface MinorProgramRow {
  id: string
  programCode: string
  programName: string
  programType: MinorProgramType
  deptId: string
  deptName?: string
  requiredCredits: string
  gpaThreshold: string
  applyStartTime: string
  applyEndTime: string
  studyDurationYears?: string
  status: MinorProgramStatus
  description?: string
  remark?: string
  courseCount?: number
  approvedCount?: number
  /** 学生端「可申请项目」附带：本人最近一次申请状态。 */
  appliedStatus?: MinorApplyStatus | ''
}

/** 学生端可申请项目行，附带资格预判字段。 */
export interface MinorAvailableProgram extends MinorProgramRow {
  gpa?: string
  threshold?: string
  inWindow?: boolean
  eligible?: boolean
}

/** 项目下拉选项。 */
export interface MinorProgramOption {
  id: string
  programCode: string
  programName: string
  programType: MinorProgramType
  requiredCredits?: string
}

/** 项目课程明细（管理端课程设置 / 学生端项目课程）。 */
export interface MinorProgramCourseRow {
  id: string
  programId?: string
  courseId: string
  courseCode: string
  courseName: string
  termNo?: number | string
  credit: string
  assessType?: string
  sortNo?: number | string
  remark?: string
  courseCredit?: string
  courseAssessType?: string
  /** 学生端课程修读状态（PASSED/STUDYING/FAILED/NOT_STARTED）。 */
  status?: MinorCourseStatus
  passedCount?: number
  studyingCount?: number
  failedCount?: number
}

/** 项目详情。 */
export interface MinorProgramDetail extends MinorProgramRow {
  courses: MinorProgramCourseRow[]
}

/** 项目保存入参（POST / PUT）。 */
export interface MinorProgramSaveInput {
  programCode: string
  programName: string
  programType: MinorProgramType
  deptId: string
  requiredCredits: string
  gpaThreshold: string
  applyStartTime: string
  applyEndTime: string
  studyDurationYears?: string
  description?: string
  remark?: string
}

/** 课程设置保存入参中的单行。 */
export interface MinorCourseSaveItem {
  courseId: string
  termNo?: number | string
  credit: string
  assessType?: string
  sortNo?: number | string
  remark?: string
}

/** 发布前校验结果。 */
export interface MinorProgramValidateResult {
  courseCount: number
  courseCredits: string
  requiredCredits: string
  valid: boolean
  /** 后端若返回 errors 数组，一并透传。 */
  errors?: string[]
}

/** 学生申请行。 */
export interface MinorApplyRow {
  id: string
  applyNo: string
  programId: string
  applyId?: string
  applyType?: string
  gpaSnapshot?: string
  status: MinorApplyStatus
  applyTime?: string
  finishTime?: string
  remark?: string
  studentId?: string
  studentNo?: string
  studentName?: string
  programCode?: string
  programName?: string
  programType?: MinorProgramType
  requiredCredits?: string
  gpaThreshold?: string
  programStatus?: MinorProgramStatus
}

/** 申请资格检查结果。 */
export interface MinorEligibility {
  programId: string
  programName: string
  programType: MinorProgramType
  gpa: string
  threshold: string
  eligible: boolean
  reasons: string[]
  existingStatus?: MinorApplyStatus | ''
}

/** 管理端申请统计。 */
export interface MinorApplyStats {
  programCount: number
  publishedCount: number
  applyCount: number
  approvedCount: number
  selectionCount: number
}

/** 学生端项目课程行（含修读状态）。 */
export interface MinorStudentCourseRow extends MinorProgramCourseRow {
  status: MinorCourseStatus
}

/** 可选教学班行。 */
export interface MinorClassRow {
  id: string
  classCode: string
  className: string
  courseId: string
  classType?: string
  credit?: string
  capacity?: string
  selectedCount?: string
  mainTeacherId?: string
  status?: string
  courseCode?: string
  courseName?: string
  scheduleText?: string
}

/** 我的辅修选课行。 */
export interface MinorSelectionRow {
  id: string
  termId?: string
  classId: string
  courseId: string
  applyType?: string
  status: MinorSelectionStatus
  credits?: string
  selectedTime?: string
  withdrawnTime?: string
  sourceApplyId?: string
  classCode?: string
  className?: string
  classType?: string
  courseCode?: string
  courseName?: string
  programName?: string
}

/** 学分进度。 */
export interface MinorProgress {
  applyId: string
  programId: string
  programName: string
  programType: MinorProgramType
  requiredCredits: string
  earnedCredits: string
  studyingCredits: string
  gapCredits: string
  /** 完成百分比（后端保留 1 位小数）。 */
  completionRate: string
  courses: MinorStudentCourseRow[]
}

/** 延长修读申请行。 */
export interface MinorExtendRow {
  id: string
  applyNo: string
  studentId?: string
  studentNo?: string
  studentName?: string
  extendType?: string
  currentMaxEndDate?: string
  requestedEndDate: string
  reason?: string
  status: MinorExtendStatus
  applyTime?: string
  finishTime?: string
  remark?: string
}

/** 延长申请入参。 */
export interface MinorExtendCreateInput {
  requestedEndDate: string
  reason: string
}

// ---------------------------------------------------------------------------
// 查询参数
// ---------------------------------------------------------------------------

export interface MinorProgramQuery {
  keyword?: string
  programType?: string
  status?: string
  pageNum?: number
  pageSize?: number
}

export interface MinorApplyAdminQuery {
  programId?: string
  status?: string
  keyword?: string
  pageNum?: number
  pageSize?: number
}

export interface MinorExtendAdminQuery {
  status?: string
  keyword?: string
  pageNum?: number
  pageSize?: number
}

// ---------------------------------------------------------------------------
// normalize 工具（与 teaching.ts 保持同一套约定）
// ---------------------------------------------------------------------------

type UnknownRecord = Record<string, unknown>

/** 是否普通对象（排除数组 / null）。 */
function isPlainObject(value: unknown): value is UnknownRecord {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

/** snake_case → camelCase。 */
function camelKey(key: string): string {
  return key.replace(/_([a-z0-9])/g, (_match, char: string) => char.toUpperCase())
}

/** 递归把行数据 key 统一成 camelCase（数组递归为数组）。 */
function normalizeRow(raw: unknown): UnknownRecord {
  if (Array.isArray(raw)) {
    return { list: raw.map((item) => normalizeRow(item)) }
  }
  if (!isPlainObject(raw)) return {}
  const result: UnknownRecord = {}
  Object.entries(raw).forEach(([key, value]) => {
    const normalizedKey = camelKey(key)
    if (Array.isArray(value)) {
      result[normalizedKey] = value.map((item) => normalizeRow(item))
    } else if (isPlainObject(value)) {
      result[normalizedKey] = normalizeRow(value)
    } else {
      result[normalizedKey] = value
    }
  })
  return result
}

function text(value: unknown): string {
  if (value === null || value === undefined) return ''
  if (typeof value === 'string') return value
  return String(value)
}

/** 依次取第一个非空字段的文本值。 */
function pickText(source: UnknownRecord, ...keys: string[]): string {
  for (const key of keys) {
    const value = source[key]
    if (value !== null && value !== undefined && value !== '') return text(value)
  }
  return ''
}

/** 依次取第一个非空字段的原始值。 */
function pickValue(source: UnknownRecord, ...keys: string[]): unknown {
  for (const key of keys) {
    const value = source[key]
    if (value !== null && value !== undefined) return value
  }
  return undefined
}

function pickNumber(source: UnknownRecord, ...keys: string[]): number {
  const value = Number(pickValue(source, ...keys))
  return Number.isFinite(value) ? value : 0
}

function pickBool(source: UnknownRecord, ...keys: string[]): boolean {
  return Boolean(pickValue(source, ...keys))
}

/** 兼容数组 / {records} / {list} / {rows} / {items} 列表响应。 */
function normalizeList<T>(raw: unknown, map: (row: UnknownRecord) => T): T[] {
  if (Array.isArray(raw)) return raw.map((item) => map(normalizeRow(item)))
  const source = normalizeRow(raw)
  const list = pickValue(source, 'records', 'list', 'rows', 'items')
  if (!Array.isArray(list)) return []
  return list.map((item) => map(normalizeRow(item)))
}

/** 分页响应归一化：兼容分页对象或直接数组。 */
function normalizePage<T>(raw: unknown, map: (row: UnknownRecord) => T): PageResult<T> {
  if (Array.isArray(raw)) {
    const records = raw.map((item) => map(normalizeRow(item)))
    return {
      records,
      total: String(records.length),
      pageNum: '1',
      pageSize: String(records.length)
    }
  }
  const source = normalizeRow(raw)
  const list = pickValue(source, 'records', 'list', 'rows', 'items')
  const records = Array.isArray(list) ? list.map((item) => map(normalizeRow(item))) : []
  return {
    records,
    total: pickText(source, 'total') || String(records.length),
    pageNum: pickText(source, 'pageNum') || '1',
    pageSize: pickText(source, 'pageSize') || String(records.length)
  }
}

/** 请求体中需要发 JSON 数字的字段（Long/Integer）。 */
const WIRE_NUMBER_KEYS = new Set([
  'pageNum',
  'pageSize',
  'programId',
  'applyId',
  'courseId',
  'classId',
  'deptId',
  'studentId',
  'termNo',
  'sortNo',
  'termId',
  'mainTeacherId',
  'capacity'
])

/**
 * 请求体把 ID 类字符串转回数字：后端 Long/Integer 字段用 ((Number) v).longValue()。
 * BigDecimal（学分 / 绩点）保持字符串，避免 JavaScript 浮点精度问题。
 */
function toWire(value: unknown, keyHint = ''): unknown {
  if (value === null || value === undefined) return value
  if (Array.isArray(value)) return value.map((item) => toWire(item, keyHint))
  if (isPlainObject(value)) {
    const result: UnknownRecord = {}
    Object.entries(value).forEach(([key, item]) => {
      result[key] = toWire(item, key)
    })
    return result
  }
  if (typeof value === 'number') return value
  if (typeof value === 'string') {
    const isIdKey = keyHint === 'id' || /Ids?$/.test(keyHint) || WIRE_NUMBER_KEYS.has(keyHint)
    if (isIdKey && /^\d+$/.test(value)) return Number(value)
  }
  return value
}

// ---------------------------------------------------------------------------
// 行归一化
// ---------------------------------------------------------------------------

export function normalizeProgramRow(raw: UnknownRecord): MinorProgramRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    programCode: pickText(source, 'programCode'),
    programName: pickText(source, 'programName'),
    programType: (pickText(source, 'programType') || 'MINOR_DEGREE') as MinorProgramType,
    deptId: pickText(source, 'deptId'),
    deptName: pickText(source, 'deptName'),
    requiredCredits: pickText(source, 'requiredCredits'),
    gpaThreshold: pickText(source, 'gpaThreshold'),
    applyStartTime: pickText(source, 'applyStartTime'),
    applyEndTime: pickText(source, 'applyEndTime'),
    studyDurationYears: pickText(source, 'studyDurationYears'),
    status: (pickText(source, 'status') || 'DRAFT') as MinorProgramStatus,
    description: pickText(source, 'description'),
    remark: pickText(source, 'remark'),
    courseCount: pickNumber(source, 'courseCount'),
    approvedCount: pickNumber(source, 'approvedCount'),
    appliedStatus: pickText(source, 'appliedStatus') as MinorApplyStatus | ''
  }
}

function normalizeAvailableProgramRow(raw: UnknownRecord): MinorAvailableProgram {
  const source = normalizeRow(raw)
  return {
    ...normalizeProgramRow(source),
    gpa: pickText(source, 'gpa'),
    threshold: pickText(source, 'threshold'),
    inWindow: pickBool(source, 'inWindow'),
    eligible: pickBool(source, 'eligible')
  }
}

function normalizeProgramOptionRow(raw: UnknownRecord): MinorProgramOption {
  const source = normalizeRow(raw)
  return {
    id: pickText(source, 'id'),
    programCode: pickText(source, 'programCode'),
    programName: pickText(source, 'programName'),
    programType: (pickText(source, 'programType') || 'MINOR_DEGREE') as MinorProgramType,
    requiredCredits: pickText(source, 'requiredCredits')
  }
}

function normalizeProgramCourseRow(raw: UnknownRecord): MinorProgramCourseRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id', 'courseId'),
    programId: pickText(source, 'programId'),
    courseId: pickText(source, 'courseId'),
    courseCode: pickText(source, 'courseCode'),
    courseName: pickText(source, 'courseName'),
    termNo: pickText(source, 'termNo'),
    credit: pickText(source, 'credit', 'courseCredit'),
    assessType: pickText(source, 'assessType', 'courseAssessType'),
    sortNo: pickText(source, 'sortNo'),
    remark: pickText(source, 'remark'),
    courseCredit: pickText(source, 'courseCredit'),
    courseAssessType: pickText(source, 'courseAssessType'),
    status: (pickText(source, 'status') || 'NOT_STARTED') as MinorCourseStatus,
    passedCount: pickNumber(source, 'passedCount'),
    studyingCount: pickNumber(source, 'studyingCount'),
    failedCount: pickNumber(source, 'failedCount')
  }
}

function normalizeApplyRow(raw: UnknownRecord): MinorApplyRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    applyNo: pickText(source, 'applyNo'),
    programId: pickText(source, 'programId'),
    applyId: pickText(source, 'applyId'),
    applyType: pickText(source, 'applyType'),
    gpaSnapshot: pickText(source, 'gpaSnapshot'),
    status: (pickText(source, 'status') || 'PENDING') as MinorApplyStatus,
    applyTime: pickText(source, 'applyTime'),
    finishTime: pickText(source, 'finishTime'),
    remark: pickText(source, 'remark'),
    studentId: pickText(source, 'studentId'),
    studentNo: pickText(source, 'studentNo'),
    studentName: pickText(source, 'studentName'),
    programCode: pickText(source, 'programCode'),
    programName: pickText(source, 'programName'),
    programType: (pickText(source, 'programType') || undefined) as MinorProgramType | undefined,
    requiredCredits: pickText(source, 'requiredCredits'),
    gpaThreshold: pickText(source, 'gpaThreshold'),
    programStatus: (pickText(source, 'programStatus') || undefined) as
      | MinorProgramStatus
      | undefined
  }
}

function normalizeEligibility(raw: unknown): MinorEligibility {
  const source = normalizeRow(raw)
  const reasonRaw = pickValue(source, 'reasons')
  const reasons = Array.isArray(reasonRaw)
    ? reasonRaw.map((item) => text(item)).filter((item) => item.length > 0)
    : []
  return {
    programId: pickText(source, 'programId'),
    programName: pickText(source, 'programName'),
    programType: (pickText(source, 'programType') || 'MINOR_DEGREE') as MinorProgramType,
    gpa: pickText(source, 'gpa'),
    threshold: pickText(source, 'threshold'),
    eligible: pickBool(source, 'eligible') && reasons.length === 0,
    reasons,
    existingStatus: pickText(source, 'existingStatus') as MinorApplyStatus | ''
  }
}

function normalizeClassRow(raw: UnknownRecord): MinorClassRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    classCode: pickText(source, 'classCode'),
    className: pickText(source, 'className'),
    courseId: pickText(source, 'courseId'),
    classType: pickText(source, 'classType'),
    credit: pickText(source, 'credit'),
    capacity: pickText(source, 'capacity'),
    selectedCount: pickText(source, 'selectedCount'),
    mainTeacherId: pickText(source, 'mainTeacherId'),
    status: pickText(source, 'status'),
    courseCode: pickText(source, 'courseCode'),
    courseName: pickText(source, 'courseName'),
    scheduleText: pickText(source, 'scheduleText')
  }
}

function normalizeSelectionRow(raw: UnknownRecord): MinorSelectionRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    termId: pickText(source, 'termId'),
    classId: pickText(source, 'classId'),
    courseId: pickText(source, 'courseId'),
    applyType: pickText(source, 'applyType'),
    status: (pickText(source, 'status') || 'SELECTED') as MinorSelectionStatus,
    credits: pickText(source, 'credits'),
    selectedTime: pickText(source, 'selectedTime'),
    withdrawnTime: pickText(source, 'withdrawnTime'),
    sourceApplyId: pickText(source, 'sourceApplyId'),
    classCode: pickText(source, 'classCode'),
    className: pickText(source, 'className'),
    classType: pickText(source, 'classType'),
    courseCode: pickText(source, 'courseCode'),
    courseName: pickText(source, 'courseName'),
    programName: pickText(source, 'programName')
  }
}

function normalizeStudentCourseRow(raw: UnknownRecord): MinorStudentCourseRow {
  const source = normalizeRow(raw)
  const base = normalizeProgramCourseRow(source)
  return {
    ...base,
    status: base.status ?? 'NOT_STARTED'
  }
}

function normalizeProgress(raw: unknown): MinorProgress {
  const source = normalizeRow(raw)
  const courseRaw = pickValue(source, 'courses')
  const courses = Array.isArray(courseRaw)
    ? courseRaw.map((item) => normalizeStudentCourseRow(normalizeRow(item)))
    : []
  return {
    applyId: pickText(source, 'applyId'),
    programId: pickText(source, 'programId'),
    programName: pickText(source, 'programName'),
    programType: (pickText(source, 'programType') || 'MINOR_DEGREE') as MinorProgramType,
    requiredCredits: pickText(source, 'requiredCredits'),
    earnedCredits: pickText(source, 'earnedCredits'),
    studyingCredits: pickText(source, 'studyingCredits'),
    gapCredits: pickText(source, 'gapCredits'),
    completionRate: pickText(source, 'completionRate'),
    courses
  }
}

function normalizeExtendRow(raw: UnknownRecord): MinorExtendRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    applyNo: pickText(source, 'applyNo'),
    studentId: pickText(source, 'studentId'),
    studentNo: pickText(source, 'studentNo'),
    studentName: pickText(source, 'studentName'),
    extendType: pickText(source, 'extendType'),
    currentMaxEndDate: pickText(source, 'currentMaxEndDate'),
    requestedEndDate: pickText(source, 'requestedEndDate'),
    reason: pickText(source, 'reason'),
    status: (pickText(source, 'status') || 'PENDING') as MinorExtendStatus,
    applyTime: pickText(source, 'applyTime'),
    finishTime: pickText(source, 'finishTime'),
    remark: pickText(source, 'remark')
  }
}

function normalizeStats(raw: unknown): MinorApplyStats {
  const source = normalizeRow(raw)
  return {
    programCount: pickNumber(source, 'programCount'),
    publishedCount: pickNumber(source, 'publishedCount'),
    applyCount: pickNumber(source, 'applyCount'),
    approvedCount: pickNumber(source, 'approvedCount'),
    selectionCount: pickNumber(source, 'selectionCount')
  }
}

// ---------------------------------------------------------------------------
// 项目接口（管理端）
// ---------------------------------------------------------------------------

/** GET /api/minor/programs —— 项目分页。 */
export function fetchMinorPrograms(params: MinorProgramQuery = {}): Promise<PageResult<MinorProgramRow>> {
  return request<unknown>({
    url: '/minor/programs',
    method: 'get',
    params: toWire(params)
  }).then((raw) => normalizePage(raw, normalizeProgramRow))
}

/** GET /api/minor/programs/options —— 已发布项目下拉。 */
export function fetchMinorProgramOptions(): Promise<MinorProgramOption[]> {
  return request<unknown>({ url: '/minor/programs/options', method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeProgramOptionRow)
  )
}

/** GET /api/minor/programs/{id} —— 项目详情（含课程）。 */
export function fetchMinorProgramDetail(id: string): Promise<MinorProgramDetail> {
  return request<unknown>({ url: `/minor/programs/${id}`, method: 'get' }).then((raw) => {
    const source = normalizeRow(raw)
    const base = normalizeProgramRow(source)
    const courseRaw = pickValue(source, 'courses')
    const courses = Array.isArray(courseRaw)
      ? courseRaw.map((item) => normalizeProgramCourseRow(normalizeRow(item)))
      : []
    return { ...base, courses }
  })
}

/** POST /api/minor/programs —— 新建项目，返回新 ID。 */
export function createMinorProgram(payload: MinorProgramSaveInput): Promise<string> {
  return request<unknown>({
    url: '/minor/programs',
    method: 'post',
    data: toWire(payload)
  }).then((raw) => text(raw))
}

/** PUT /api/minor/programs/{id} —— 编辑项目（仅草稿）。 */
export function updateMinorProgram(id: string, payload: MinorProgramSaveInput): Promise<void> {
  return request<void>({
    url: `/minor/programs/${id}`,
    method: 'put',
    data: toWire(payload)
  })
}

/** DELETE /api/minor/programs/{id} —— 删除项目（仅草稿且无申请）。 */
export function deleteMinorProgram(id: string): Promise<void> {
  return request<void>({ url: `/minor/programs/${id}`, method: 'delete' })
}

/** POST /api/minor/programs/{id}/publish —— 发布。 */
export function publishMinorProgram(id: string): Promise<void> {
  return request<void>({ url: `/minor/programs/${id}/publish`, method: 'post' })
}

/** POST /api/minor/programs/{id}/close —— 关闭。 */
export function closeMinorProgram(id: string): Promise<void> {
  return request<void>({ url: `/minor/programs/${id}/close`, method: 'post' })
}

/** GET /api/minor/programs/{id}/courses —— 项目课程明细。 */
export function fetchMinorProgramCourses(id: string): Promise<MinorProgramCourseRow[]> {
  return request<unknown>({ url: `/minor/programs/${id}/courses`, method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeProgramCourseRow)
  )
}

/** PUT /api/minor/programs/{id}/courses —— 覆盖保存课程设置。 */
export function saveMinorProgramCourses(
  id: string,
  courses: MinorCourseSaveItem[]
): Promise<void> {
  return request<void>({
    url: `/minor/programs/${id}/courses`,
    method: 'put',
    data: toWire({ courses })
  })
}

/** POST /api/minor/programs/{id}/validate —— 发布前校验（不抛错）。 */
export function validateMinorProgram(id: string): Promise<MinorProgramValidateResult> {
  return request<unknown>({ url: `/minor/programs/${id}/validate`, method: 'post' }).then((raw) => {
    const source = normalizeRow(raw)
    const errorRaw = pickValue(source, 'errors')
    const errors = Array.isArray(errorRaw)
      ? errorRaw.map((item) => text(item)).filter((item) => item.length > 0)
      : []
    return {
      courseCount: pickNumber(source, 'courseCount'),
      courseCredits: pickText(source, 'courseCredits'),
      requiredCredits: pickText(source, 'requiredCredits'),
      valid: pickBool(source, 'valid'),
      errors
    }
  })
}

// ---------------------------------------------------------------------------
// 申请接口（学生端）
// ---------------------------------------------------------------------------

/** GET /api/minor/applications/available —— 可申请项目列表。 */
export function fetchAvailableMinorPrograms(): Promise<MinorAvailableProgram[]> {
  return request<unknown>({ url: '/minor/applications/available', method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeAvailableProgramRow)
  )
}

/** GET /api/minor/applications/eligibility/{programId} —— 资格检查。 */
export function fetchMinorEligibility(programId: string): Promise<MinorEligibility> {
  return request<unknown>({
    url: `/minor/applications/eligibility/${programId}`,
    method: 'get'
  }).then((raw) => normalizeEligibility(raw))
}

/** POST /api/minor/applications —— 提交申请，返回申请 ID。 */
export function submitMinorApplication(payload: {
  programId: string
  remark?: string
}): Promise<string> {
  return request<unknown>({
    url: '/minor/applications',
    method: 'post',
    data: toWire(payload)
  }).then((raw) => text(raw))
}

/** GET /api/minor/applications/my —— 我的申请。 */
export function fetchMyMinorApplications(): Promise<MinorApplyRow[]> {
  return request<unknown>({ url: '/minor/applications/my', method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeApplyRow)
  )
}

/** GET /api/minor/applications/my-programs —— 我已通过的辅修项目。 */
export function fetchMyMinorPrograms(): Promise<MinorApplyRow[]> {
  return request<unknown>({ url: '/minor/applications/my-programs', method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeApplyRow)
  )
}

/** GET /api/minor/applications/{id} —— 申请详情（本人或管理员）。 */
export function fetchMinorApplicationDetail(id: string): Promise<MinorApplyRow> {
  return request<unknown>({ url: `/minor/applications/${id}`, method: 'get' }).then((raw) =>
    normalizeApplyRow(normalizeRow(raw))
  )
}

/** POST /api/minor/applications/{id}/withdraw —— 撤回（仅待审核）。 */
export function withdrawMinorApplication(id: string): Promise<void> {
  return request<void>({ url: `/minor/applications/${id}/withdraw`, method: 'post' })
}

// ---------------------------------------------------------------------------
// 申请接口（管理端）
// ---------------------------------------------------------------------------

/** GET /api/minor/applications/admin —— 管理端申请分页。 */
export function fetchAdminMinorApplications(
  params: MinorApplyAdminQuery = {}
): Promise<PageResult<MinorApplyRow>> {
  return request<unknown>({
    url: '/minor/applications/admin',
    method: 'get',
    params: toWire(params)
  }).then((raw) => normalizePage(raw, normalizeApplyRow))
}

/** POST /api/minor/applications/{id}/approve —— 审核通过。 */
export function approveMinorApplication(id: string): Promise<void> {
  return request<void>({ url: `/minor/applications/${id}/approve`, method: 'post' })
}

/** POST /api/minor/applications/{id}/reject —— 驳回（必须填写意见）。 */
export function rejectMinorApplication(id: string, comment: string): Promise<void> {
  return request<void>({
    url: `/minor/applications/${id}/reject`,
    method: 'post',
    data: { comment }
  })
}

/** GET /api/minor/applications/stats —— 管理端申请统计卡片。 */
export function fetchMinorApplicationStats(): Promise<MinorApplyStats> {
  return request<unknown>({ url: '/minor/applications/stats', method: 'get' }).then((raw) =>
    normalizeStats(raw)
  )
}

// ---------------------------------------------------------------------------
// 选课接口（学生端）
// ---------------------------------------------------------------------------

/** GET /api/minor/courses/program?applyId= —— 我的项目课程（含修读状态）。 */
export function fetchMinorProgramCourseList(applyId: string): Promise<MinorStudentCourseRow[]> {
  return request<unknown>({
    url: '/minor/courses/program',
    method: 'get',
    params: { applyId: Number(applyId) }
  }).then((raw) => normalizeList(raw, normalizeStudentCourseRow))
}

/** GET /api/minor/courses/selectable?applyId= —— 可选教学班。 */
export function fetchSelectableMinorClasses(applyId: string): Promise<MinorClassRow[]> {
  return request<unknown>({
    url: '/minor/courses/selectable',
    method: 'get',
    params: { applyId: Number(applyId) }
  }).then((raw) => normalizeList(raw, normalizeClassRow))
}

/** POST /api/minor/courses/select —— 选课，返回选课记录 ID。 */
export function selectMinorCourse(payload: { applyId: string; classId: string }): Promise<string> {
  return request<unknown>({
    url: '/minor/courses/select',
    method: 'post',
    data: toWire(payload)
  }).then((raw) => text(raw))
}

/** DELETE /api/minor/courses/selections/{id} —— 退选。 */
export function dropMinorSelection(selectionId: string): Promise<void> {
  return request<void>({ url: `/minor/courses/selections/${selectionId}`, method: 'delete' })
}

/** GET /api/minor/courses/my-selections —— 我的辅修选课。 */
export function fetchMyMinorSelections(): Promise<MinorSelectionRow[]> {
  return request<unknown>({ url: '/minor/courses/my-selections', method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeSelectionRow)
  )
}

/** GET /api/minor/courses/progress?applyId= —— 学分进度。 */
export function fetchMinorProgress(applyId: string): Promise<MinorProgress> {
  return request<unknown>({
    url: '/minor/courses/progress',
    method: 'get',
    params: { applyId: Number(applyId) }
  }).then((raw) => normalizeProgress(raw))
}

// ---------------------------------------------------------------------------
// 延长修读接口
// ---------------------------------------------------------------------------

/** POST /api/minor/extends —— 发起延长修读申请。 */
export function submitMinorExtend(payload: MinorExtendCreateInput): Promise<string> {
  return request<unknown>({
    url: '/minor/extends',
    method: 'post',
    data: payload
  }).then((raw) => text(raw))
}

/** GET /api/minor/extends/my —— 我的延长申请（后端返回 snake_case）。 */
export function fetchMyMinorExtends(): Promise<MinorExtendRow[]> {
  return request<unknown>({ url: '/minor/extends/my', method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeExtendRow)
  )
}

/** POST /api/minor/extends/{id}/withdraw —— 撤回延长申请。 */
export function withdrawMinorExtend(id: string): Promise<void> {
  return request<void>({ url: `/minor/extends/${id}/withdraw`, method: 'post' })
}

/** GET /api/minor/extends/admin —— 管理端延长申请分页。 */
export function fetchAdminMinorExtends(
  params: MinorExtendAdminQuery = {}
): Promise<PageResult<MinorExtendRow>> {
  return request<unknown>({
    url: '/minor/extends/admin',
    method: 'get',
    params: toWire(params)
  }).then((raw) => normalizePage(raw, normalizeExtendRow))
}

/** GET /api/minor/extends/{id} —— 延长申请详情（管理端）。 */
export function fetchMinorExtendDetail(id: string): Promise<MinorExtendRow> {
  return request<unknown>({ url: `/minor/extends/${id}`, method: 'get' }).then((raw) =>
    normalizeExtendRow(normalizeRow(raw))
  )
}

/** POST /api/minor/extends/{id}/approve —— 通过延长申请。 */
export function approveMinorExtend(id: string): Promise<void> {
  return request<void>({ url: `/minor/extends/${id}/approve`, method: 'post' })
}

/** POST /api/minor/extends/{id}/reject —— 驳回延长申请。 */
export function rejectMinorExtend(id: string, comment?: string): Promise<void> {
  return request<void>({
    url: `/minor/extends/${id}/reject`,
    method: 'post',
    data: comment ? { comment } : {}
  })
}