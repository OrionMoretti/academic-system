/**
 * 模块 3「开课与排课」接口封装（/api/teaching/*）。
 *
 * 后端约定（docs/12 第 5、6 节 + jwc-academic TeachingDtos）：
 * - 分页统一返回 PageResult<T>，total/pageNum/pageSize 为字符串；
 * - ID / 金额 / 学分 / 绩点在响应中统一按 string 接收；周次、节次等 Integer 用 number；
 * - 列表行可能返回 camelCase（SQL 别名）或 snake_case（SELECT *），这里统一 normalize；
 * - 请求体中的 Long/Integer 需要发 JSON 数字，通过 toWire() 统一转换；
 * - 保存排课前后端会做冲突检测，前端保存前也先调 /conflicts 预览（不落库）。
 */
import { request, TOKEN_KEY } from './http'
import type { PageResult } from './base'

type Dict = Record<string, unknown>

/** 下拉选项（与 base.ts 的 BaseOption 结构一致）。 */
export interface TeachingOption {
  id: string
  name: string
  code?: string
}

// ---------------------------------------------------------------------------
// 通用 normalize 工具
// ---------------------------------------------------------------------------

function camelKey(key: string): string {
  return key.replace(/_([a-z0-9])/g, (_match, ch: string) => ch.toUpperCase())
}

function isPlainObject(value: unknown): value is Dict {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

/**
 * 递归把 snake_case 键名转成 camelCase；值保持原样（含 JSON 字符串形式的 oldSnapshot）。
 * 这样页面只需要面对 camelCase 字段。
 */
export function normalizeRow(raw: unknown): Dict {
  if (Array.isArray(raw)) return { list: raw.map((item) => normalizeRow(item)) }
  if (!isPlainObject(raw)) return {}
  const out: Dict = {}
  for (const [key, value] of Object.entries(raw)) {
    const nextKey = camelKey(key)
    if (Array.isArray(value)) {
      out[nextKey] = value.map((item) => (isPlainObject(item) ? normalizeRow(item) : item))
    } else if (isPlainObject(value)) {
      out[nextKey] = normalizeRow(value)
    } else {
      out[nextKey] = value
    }
  }
  return out
}

function text(value: unknown): string {
  if (value === null || value === undefined) return ''
  return String(value)
}

function pickText(source: Dict, ...keys: string[]): string {
  for (const key of keys) {
    const value = source[key]
    if (value !== null && value !== undefined && value !== '') return String(value)
  }
  return ''
}

function pickValue(source: Dict, ...keys: string[]): unknown {
  for (const key of keys) {
    const value = source[key]
    if (value !== null && value !== undefined && value !== '') return value
  }
  return undefined
}

function pickNumber(source: Dict, ...keys: string[]): number {
  const value = pickValue(source, ...keys)
  if (value === undefined) return 0
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : 0
}

function pickBool(source: Dict, ...keys: string[]): boolean {
  const value = pickValue(source, ...keys)
  if (typeof value === 'boolean') return value
  if (typeof value === 'number') return value !== 0
  if (typeof value === 'string') return value === '1' || value.toLowerCase() === 'true'
  return false
}

/** 把接口返回的列表形状（数组 / records / list / rows）统一成数组。 */
export function normalizeList(raw: unknown): Dict[] {
  if (Array.isArray(raw)) return raw.map((item) => normalizeRow(item))
  const source = isPlainObject(raw) ? normalizeRow(raw) : {}
  const candidate = source.records ?? source.list ?? source.rows ?? source.items
  if (Array.isArray(candidate)) return candidate.map((item) => normalizeRow(item))
  return []
}

function normalizePage<T>(raw: unknown, map: (source: Dict) => T): PageResult<T> {
  const source = isPlainObject(raw) ? normalizeRow(raw) : {}
  const records = Array.isArray(source.records)
    ? (source.records as unknown[]).map((item) => map(normalizeRow(item)))
    : normalizeList(raw).map(map)
  return {
    records,
    total: pickText(source, 'total') || String(records.length),
    pageNum: pickText(source, 'pageNum') || '1',
    pageSize: pickText(source, 'pageSize') || String(records.length)
  }
}

function toNumber(value: unknown): number | undefined {
  if (value === null || value === undefined || value === '') return undefined
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : undefined
}

const WIRE_NUMBER_KEYS = new Set([
  'pageNum',
  'pageSize',
  'gradeYear',
  'expectedClassCount',
  'expectedStudents',
  'classCount',
  'totalHours',
  'capacity',
  'teachHours',
  'weeklySessions',
  'maxSeconds',
  'weekStart',
  'weekEnd',
  'startSection',
  'endSection',
  'expectedPeople',
  'version',
  'selectedCount'
])

/**
 * 请求体转换：ID 字段（xxxId / xxxIds / id）与已知数值字段转成 JSON 数字。
 * BigDecimal（credit/绩点/金额）保持字符串，避免精度丢失。
 */
function toWire(value: unknown, keyHint = ''): unknown {
  if (Array.isArray(value)) return value.map((item) => toWire(item))
  if (isPlainObject(value)) {
    const out: Dict = {}
    for (const [key, child] of Object.entries(value)) {
      if (child === undefined || child === null) continue
      out[key] = toWire(child, key)
    }
    return out
  }
  if (typeof value === 'string') {
    const isIdKey = keyHint === 'id' || /Id$/.test(keyHint) || /Ids$/.test(keyHint)
    if ((isIdKey || WIRE_NUMBER_KEYS.has(keyHint)) && value.trim() !== '') {
      const parsed = Number(value)
      if (Number.isFinite(parsed)) return parsed
    }
  }
  return value
}

// ---------------------------------------------------------------------------
// 1. 开课计划
// ---------------------------------------------------------------------------

export type PlanStatus = 'DRAFT' | 'SUBMITTED' | 'APPROVED' | 'CANCELED'

export interface TeachingPlanRow {
  id: string
  planCode: string
  termId: string
  termName: string
  courseId: string
  courseCode: string
  courseName: string
  deptId: string
  deptName: string
  programId: string
  programName: string
  gradeYear: string
  majorId: string
  majorName: string
  directionId: string
  directionName: string
  expectedClassCount: number
  expectedStudents: number
  classCount: number
  status: PlanStatus
  submitBy: string
  submitTime: string
  approveTime: string
  remark: string
  [key: string]: unknown
}

export interface TeachingPlanQuery {
  pageNum?: number
  pageSize?: number
  termId?: string
  deptId?: string
  status?: string
  programId?: string
  gradeYear?: string
  keyword?: string
}

export interface PlanSaveInput {
  termId: string
  courseId: string
  deptId: string
  programId?: string
  gradeYear?: string
  majorId?: string
  directionId?: string
  expectedClassCount?: number
  expectedStudents?: number
  remark?: string
}

export interface PlanCopyInput {
  fromTermId: string
  toTermId: string
  deptId?: string
}

export interface PlanCopyResult {
  created: number
  skipped: number
  planIds: string[]
}

export interface GenerateClassesResult {
  planId?: string
  created?: number
  classIds?: string[]
  [key: string]: unknown
}

export function normalizePlan(raw: unknown): TeachingPlanRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    planCode: pickText(source, 'planCode'),
    termId: pickText(source, 'termId'),
    termName: pickText(source, 'termName', 'termCode'),
    courseId: pickText(source, 'courseId'),
    courseCode: pickText(source, 'courseCode'),
    courseName: pickText(source, 'courseName'),
    deptId: pickText(source, 'deptId'),
    deptName: pickText(source, 'deptName'),
    programId: pickText(source, 'programId'),
    programName: pickText(source, 'programName'),
    gradeYear: pickText(source, 'gradeYear'),
    majorId: pickText(source, 'majorId'),
    majorName: pickText(source, 'majorName'),
    directionId: pickText(source, 'directionId'),
    directionName: pickText(source, 'directionName'),
    expectedClassCount: pickNumber(source, 'expectedClassCount'),
    expectedStudents: pickNumber(source, 'expectedStudents'),
    classCount: pickNumber(source, 'classCount', 'generatedClassCount'),
    status: (pickText(source, 'status') || 'DRAFT') as PlanStatus,
    submitBy: pickText(source, 'submitBy', 'submitByName'),
    submitTime: pickText(source, 'submitTime'),
    approveTime: pickText(source, 'approveTime'),
    remark: pickText(source, 'remark')
  }
}

/** GET /api/teaching/plans */
export function fetchTeachingPlans(query: TeachingPlanQuery = {}): Promise<PageResult<TeachingPlanRow>> {
  return request<PageResult<TeachingPlanRow>>({
    url: '/teaching/plans',
    method: 'get',
    params: query
  }).then((raw) => normalizePage(raw, normalizePlan))
}

/** GET /api/teaching/plans/{id} */
export function fetchTeachingPlanDetail(id: string): Promise<TeachingPlanRow> {
  return request<unknown>({ url: `/teaching/plans/${id}`, method: 'get' }).then(normalizePlan)
}

/** POST /api/teaching/plans */
export function createTeachingPlan(payload: PlanSaveInput): Promise<TeachingPlanRow> {
  return request<unknown>({ url: '/teaching/plans', method: 'post', data: toWire(payload) }).then(
    normalizePlan
  )
}

/** PUT /api/teaching/plans/{id} */
export function updateTeachingPlan(id: string, payload: PlanSaveInput): Promise<TeachingPlanRow> {
  return request<unknown>({
    url: `/teaching/plans/${id}`,
    method: 'put',
    data: toWire(payload)
  }).then(normalizePlan)
}

/** DELETE /api/teaching/plans/{id} */
export function deleteTeachingPlan(id: string): Promise<void> {
  return request<void>({ url: `/teaching/plans/${id}`, method: 'delete' })
}

/** POST /api/teaching/plans/{id}/submit */
export function submitTeachingPlan(id: string): Promise<void> {
  return request<void>({ url: `/teaching/plans/${id}/submit`, method: 'post' })
}

/** POST /api/teaching/plans/{id}/approve */
export function approveTeachingPlan(id: string): Promise<void> {
  return request<void>({ url: `/teaching/plans/${id}/approve`, method: 'post' })
}

/** POST /api/teaching/plans/{id}/reject */
export function rejectTeachingPlan(id: string, reason: string): Promise<void> {
  return request<void>({
    url: `/teaching/plans/${id}/reject`,
    method: 'post',
    data: { reason }
  })
}

/** POST /api/teaching/plans/{id}/cancel */
export function cancelTeachingPlan(id: string): Promise<void> {
  return request<void>({ url: `/teaching/plans/${id}/cancel`, method: 'post' })
}

/** POST /api/teaching/plans/copy */
export function copyTeachingPlans(payload: PlanCopyInput): Promise<PlanCopyResult> {
  return request<unknown>({ url: '/teaching/plans/copy', method: 'post', data: toWire(payload) }).then(
    (raw) => {
      const source = normalizeRow(raw)
      const ids = source.planIds ?? source.ids
      return {
        created: pickNumber(source, 'created'),
        skipped: pickNumber(source, 'skipped'),
        planIds: Array.isArray(ids) ? ids.map((item) => String(item)) : []
      }
    }
  )
}

/** POST /api/teaching/plans/{id}/generate-classes */
export function generateTeachingClasses(
  id: string,
  classCount?: number
): Promise<GenerateClassesResult> {
  return request<unknown>({
    url: `/teaching/plans/${id}/generate-classes`,
    method: 'post',
    data: toWire({ classCount })
  }).then((raw) => normalizeRow(raw) as GenerateClassesResult)
}

// ---------------------------------------------------------------------------
// 2. 教学班
// ---------------------------------------------------------------------------

export type ClassStatus = 'OPEN' | 'CLOSED' | 'CANCELED'
export type ClassType = 'NORMAL' | 'RETAKE' | 'MINOR' | 'MICRO' | 'ENGLISH_REPLACE'
export type TeacherRole = 'MAIN' | 'ASSISTANT' | 'LAB'
export type ScopeType = 'CLASS' | 'MAJOR' | 'DIRECTION' | 'GRADE' | 'STUDENT'

export interface TeachingClassRow {
  id: string
  planId: string
  classCode: string
  className: string
  courseId: string
  courseCode: string
  courseName: string
  termId: string
  termName: string
  deptId: string
  deptName: string
  classType: ClassType | string
  credit: string
  totalHours: number
  capacity: number
  selectedCount: number
  mainTeacherId: string
  mainTeacherName: string
  campus: string
  status: ClassStatus
  version: number
  remark: string
  scheduleCount: number
  [key: string]: unknown
}

export interface ClassTeacherRow {
  id?: string
  classId?: string
  teacherId: string
  teacherNo: string
  teacherName: string
  teacherRole: TeacherRole | string
  teachHours: number
}

export interface ClassScopeRow {
  id?: string
  classId?: string
  scopeType: ScopeType | string
  refId: string
  refName: string
  refCode: string
  isRequired: boolean
}

export interface ClassTextbookRow {
  id?: string
  classId?: string
  textbookId: string
  textbookName: string
  textbookCode: string
  orderRequired: boolean
  discountPrice: string
  remark: string
}

export interface ClassStudentRow {
  studentId: string
  studentNo: string
  studentName: string
  className: string
  majorName: string
  selectType: string
  selectTime: string
  status: string
  [key: string]: unknown
}

export interface TeachingClassQuery {
  pageNum?: number
  pageSize?: number
  termId?: string
  deptId?: string
  courseId?: string
  status?: string
  keyword?: string
}

export interface TeachingClassOption {
  id: string
  name: string
  code: string
  courseName: string
  termId: string
  [key: string]: unknown
}

export interface ClassSaveInput {
  planId: string
  classCode?: string
  className?: string
  courseId: string
  termId: string
  deptId: string
  classType?: string
  credit?: string
  totalHours?: number
  capacity?: number
  mainTeacherId?: string
  campus?: string
  version?: number
  remark?: string
}

export interface TeacherAssignItem {
  teacherId: string
  teacherRole: string
  teachHours?: number
}

export interface ScopeAssignItem {
  scopeType: string
  refId: string
  isRequired?: boolean
}

/** 开课范围编辑器的行结构（ClassScopeEditor 使用）。 */
export interface TeachingScopeItem {
  scopeType: string
  refId: string
  isRequired: boolean
  refName?: string
  refCode?: string
}

export interface TextbookAssignItem {
  textbookId: string
  orderRequired?: boolean
  discountPrice?: string
  remark?: string
}

export function normalizeClass(raw: unknown): TeachingClassRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    planId: pickText(source, 'planId'),
    classCode: pickText(source, 'classCode'),
    className: pickText(source, 'className'),
    courseId: pickText(source, 'courseId'),
    courseCode: pickText(source, 'courseCode'),
    courseName: pickText(source, 'courseName'),
    termId: pickText(source, 'termId'),
    termName: pickText(source, 'termName', 'termCode'),
    deptId: pickText(source, 'deptId'),
    deptName: pickText(source, 'deptName'),
    classType: pickText(source, 'classType') || 'NORMAL',
    credit: pickText(source, 'credit'),
    totalHours: pickNumber(source, 'totalHours'),
    capacity: pickNumber(source, 'capacity'),
    selectedCount: pickNumber(source, 'selectedCount'),
    mainTeacherId: pickText(source, 'mainTeacherId'),
    mainTeacherName: pickText(source, 'mainTeacherName', 'teacherName'),
    campus: pickText(source, 'campus'),
    status: (pickText(source, 'status') || 'OPEN') as ClassStatus,
    version: pickNumber(source, 'version'),
    remark: pickText(source, 'remark'),
    scheduleCount: pickNumber(source, 'scheduleCount')
  }
}

export function normalizeClassTeacher(raw: unknown): ClassTeacherRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    classId: pickText(source, 'classId'),
    teacherId: pickText(source, 'teacherId'),
    teacherNo: pickText(source, 'teacherNo'),
    teacherName: pickText(source, 'teacherName'),
    teacherRole: pickText(source, 'teacherRole') || 'MAIN',
    teachHours: pickNumber(source, 'teachHours')
  }
}

export function normalizeClassScope(raw: unknown): ClassScopeRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    classId: pickText(source, 'classId'),
    scopeType: pickText(source, 'scopeType') || 'CLASS',
    refId: pickText(source, 'refId'),
    refName: pickText(source, 'refName', 'name'),
    refCode: pickText(source, 'refCode', 'code'),
    isRequired: pickBool(source, 'isRequired')
  }
}

export function normalizeClassTextbook(raw: unknown): ClassTextbookRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    classId: pickText(source, 'classId'),
    textbookId: pickText(source, 'textbookId'),
    textbookName: pickText(source, 'textbookName', 'name'),
    textbookCode: pickText(source, 'textbookCode', 'isbn'),
    orderRequired: pickBool(source, 'orderRequired'),
    discountPrice: pickText(source, 'discountPrice'),
    remark: pickText(source, 'remark')
  }
}

export function normalizeClassStudent(raw: unknown): ClassStudentRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    studentId: pickText(source, 'studentId', 'id'),
    studentNo: pickText(source, 'studentNo'),
    studentName: pickText(source, 'studentName', 'name'),
    className: pickText(source, 'className'),
    majorName: pickText(source, 'majorName'),
    selectType: pickText(source, 'selectType'),
    selectTime: pickText(source, 'selectTime'),
    status: pickText(source, 'status')
  }
}

export function normalizeClassOption(raw: unknown): TeachingClassOption {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id', 'classId'),
    name: pickText(source, 'name', 'className'),
    code: pickText(source, 'code', 'classCode'),
    courseName: pickText(source, 'courseName'),
    termId: pickText(source, 'termId')
  }
}

/** GET /api/teaching/classes */
export function fetchTeachingClasses(
  query: TeachingClassQuery = {}
): Promise<PageResult<TeachingClassRow>> {
  return request<PageResult<TeachingClassRow>>({ url: '/teaching/classes', method: 'get', params: query }).then(
    (raw) => normalizePage(raw, normalizeClass)
  )
}

/** GET /api/teaching/classes/{id} */
export function fetchTeachingClassDetail(id: string): Promise<TeachingClassRow> {
  return request<unknown>({ url: `/teaching/classes/${id}`, method: 'get' }).then(normalizeClass)
}

/** POST /api/teaching/classes */
export function createTeachingClass(payload: ClassSaveInput): Promise<TeachingClassRow> {
  return request<unknown>({ url: '/teaching/classes', method: 'post', data: toWire(payload) }).then(normalizeClass)
}

/** PUT /api/teaching/classes/{id} */
export function updateTeachingClass(id: string, payload: ClassSaveInput): Promise<TeachingClassRow> {
  return request<unknown>({ url: `/teaching/classes/${id}`, method: 'put', data: toWire(payload) }).then(
    normalizeClass
  )
}

/** DELETE /api/teaching/classes/{id} */
export function deleteTeachingClass(id: string): Promise<void> {
  return request<void>({ url: `/teaching/classes/${id}`, method: 'delete' })
}

/** PUT /api/teaching/classes/{id}/status */
export function updateTeachingClassStatus(id: string, status: ClassStatus): Promise<void> {
  return request<void>({ url: `/teaching/classes/${id}/status`, method: 'put', data: { status } })
}

/** GET /api/teaching/classes/{id}/teachers */
export function fetchClassTeachers(id: string): Promise<ClassTeacherRow[]> {
  return request<unknown>({ url: `/teaching/classes/${id}/teachers`, method: 'get' }).then((raw) =>
    normalizeList(raw).map(normalizeClassTeacher)
  )
}

/** PUT /api/teaching/classes/{id}/teachers */
export function saveClassTeachers(id: string, teachers: TeacherAssignItem[]): Promise<void> {
  return request<void>({
    url: `/teaching/classes/${id}/teachers`,
    method: 'put',
    data: toWire({ teachers })
  })
}

/** GET /api/teaching/classes/{id}/scopes */
export function fetchClassScopes(id: string): Promise<ClassScopeRow[]> {
  return request<unknown>({ url: `/teaching/classes/${id}/scopes`, method: 'get' }).then((raw) =>
    normalizeList(raw).map(normalizeClassScope)
  )
}

/** PUT /api/teaching/classes/{id}/scopes */
export function saveClassScopes(id: string, scopes: ScopeAssignItem[]): Promise<void> {
  return request<void>({
    url: `/teaching/classes/${id}/scopes`,
    method: 'put',
    data: toWire({ scopes })
  })
}

/** GET /api/teaching/classes/{id}/students（模块 4 数据，只读） */
export function fetchClassStudents(id: string): Promise<ClassStudentRow[]> {
  return request<unknown>({ url: `/teaching/classes/${id}/students`, method: 'get' }).then((raw) =>
    normalizeList(raw).map(normalizeClassStudent)
  )
}

/** GET /api/teaching/classes/{id}/textbooks */
export function fetchClassTextbooks(id: string): Promise<ClassTextbookRow[]> {
  return request<unknown>({ url: `/teaching/classes/${id}/textbooks`, method: 'get' }).then((raw) =>
    normalizeList(raw).map(normalizeClassTextbook)
  )
}

/** PUT /api/teaching/classes/{id}/textbooks（模块 4 启用） */
export function saveClassTextbooks(id: string, textbooks: TextbookAssignItem[]): Promise<void> {
  return request<void>({
    url: `/teaching/classes/${id}/textbooks`,
    method: 'put',
    data: toWire({ textbooks })
  })
}

/** GET /api/teaching/classes/options?termId=&keyword= */
export function fetchTeachingClassOptions(
  termId?: string,
  keyword?: string
): Promise<TeachingClassOption[]> {
  return request<unknown>({
    url: '/teaching/classes/options',
    method: 'get',
    params: { termId, keyword }
  }).then((raw) => normalizeList(raw).map(normalizeClassOption))
}

/** POST /api/teaching/classes/batch */
export function batchCreateTeachingClasses(classes: ClassSaveInput[]): Promise<unknown> {
  return request<unknown>({ url: '/teaching/classes/batch', method: 'post', data: toWire({ classes }) })
}

/** POST /api/teaching/classes/{id}/copy（复制到另一学期，不带选课） */
export function copyTeachingClass(id: string, toTermId: string): Promise<TeachingClassRow> {
  return request<unknown>({
    url: `/teaching/classes/${id}/copy`,
    method: 'post',
    data: toWire({ toTermId })
  }).then(normalizeClass)
}

// ---------------------------------------------------------------------------
// 3. 排课
// ---------------------------------------------------------------------------

export type ScheduleType = 'THEORY' | 'LAB' | 'EXAM'
export type PublishStatus = 'DRAFT' | 'PUBLISHED'
export type WeekPattern = 'ALL' | 'ODD' | 'EVEN' | string

export interface ScheduleRow {
  id: string
  classId: string
  classCode: string
  className: string
  courseId: string
  courseName: string
  termId: string
  classroomId: string
  classroomName: string
  timeSlotId: string
  timeSlotCode: string
  dayOfWeek: number
  sectionStart: number
  sectionEnd: number
  startTime: string
  endTime: string
  weekStart: number
  weekEnd: number
  weekPattern: WeekPattern
  scheduleType: ScheduleType | string
  status: number
  publishStatus: PublishStatus | string
  publishTime: string
  adjustApplyId: string
  teacherNames: string
  remark: string
  [key: string]: unknown
}

export interface ScheduleQuery {
  termId?: string
  classId?: string
  teacherId?: string
  classroomId?: string
  scopeType?: string
  scopeId?: string
}

export interface ScheduleSaveInput {
  classId: string
  classroomId: string
  timeSlotId: string
  weekStart?: number
  weekEnd?: number
  weekPattern?: string
  scheduleType?: string
  remark?: string
}

export interface ScheduleConflictQuery extends ScheduleSaveInput {
  excludeScheduleId?: string
}

export interface ScheduleConflict {
  type: string
  resourceId: string
  resourceName: string
  conflictScheduleId: string
  weekText: string
  message: string
  [key: string]: unknown
}

export interface AutoRequestInput {
  termId: string
  classIds: string[]
  weeklySessions: number | Record<string, number>
  allowEvening?: boolean
  avoidFriday?: boolean
  maxSeconds?: number
}

export interface AutoAssignment {
  classId: string
  className: string
  classroomId: string
  classroomName: string
  timeSlotId: string
  timeSlotCode: string
  dayOfWeek: number
  sectionStart: number
  sectionEnd: number
  weekStart: number
  weekEnd: number
  weekPattern: string
  scheduleType: string
  [key: string]: unknown
}

export interface AutoUnassigned {
  classId: string
  className: string
  reason: string
  [key: string]: unknown
}

export interface AutoStats {
  nodes: number
  elapsedMs: number
  backtracks: number
  score: number
  [key: string]: unknown
}

export interface AutoScheduleResult {
  requestId: string
  assignments: AutoAssignment[]
  unassigned: AutoUnassigned[]
  stats: AutoStats
}

export interface AutoCommitInput {
  requestId: string
  assignments: AutoAssignment[]
}

export interface SchedulePublishStatus {
  termId: string
  totalCount: number
  publishedCount: number
  draftCount: number
  unplannedClassCount: number
  publishTime: string
  [key: string]: unknown
}

export interface TeachingTimeSlot {
  id: string
  slotCode: string
  dayOfWeek: number
  sectionStart: number
  sectionEnd: number
  startTime: string
  endTime: string
  slotType: string
  [key: string]: unknown
}

export interface ClassroomOption {
  id: string
  name: string
  roomNo: string
  buildingId: string
  buildingName: string
  roomType: string
  capacity: number
  examCapacity: number
  [key: string]: unknown
}

export interface TermWeekSpan {
  week: number
  startDate: string
  endDate: string
}

export interface TermWeekInfo {
  termId: string
  weeks: TermWeekSpan[]
}

export function normalizeSchedule(raw: unknown): ScheduleRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    classId: pickText(source, 'classId'),
    classCode: pickText(source, 'classCode'),
    className: pickText(source, 'className'),
    courseId: pickText(source, 'courseId'),
    courseName: pickText(source, 'courseName'),
    termId: pickText(source, 'termId'),
    classroomId: pickText(source, 'classroomId'),
    classroomName: pickText(source, 'classroomName'),
    timeSlotId: pickText(source, 'timeSlotId'),
    timeSlotCode: pickText(source, 'timeSlotCode'),
    dayOfWeek: pickNumber(source, 'dayOfWeek'),
    sectionStart: pickNumber(source, 'sectionStart'),
    sectionEnd: pickNumber(source, 'sectionEnd'),
    startTime: pickText(source, 'startTime'),
    endTime: pickText(source, 'endTime'),
    weekStart: pickNumber(source, 'weekStart'),
    weekEnd: pickNumber(source, 'weekEnd'),
    weekPattern: pickText(source, 'weekPattern') || 'ALL',
    scheduleType: pickText(source, 'scheduleType') || 'THEORY',
    status: pickNumber(source, 'status'),
    publishStatus: pickText(source, 'publishStatus') || 'DRAFT',
    publishTime: pickText(source, 'publishTime'),
    adjustApplyId: pickText(source, 'adjustApplyId'),
    teacherNames: pickText(source, 'teacherNames', 'teacherName'),
    remark: pickText(source, 'remark')
  }
}

export function normalizeConflict(raw: unknown): ScheduleConflict {
  const source = normalizeRow(raw)
  return {
    ...source,
    type: pickText(source, 'type') || 'UNKNOWN',
    resourceId: pickText(source, 'resourceId'),
    resourceName: pickText(source, 'resourceName', 'name'),
    conflictScheduleId: pickText(source, 'conflictScheduleId', 'scheduleId'),
    weekText: pickText(source, 'weekText', 'weeks'),
    message: pickText(source, 'message', 'description')
  }
}

export function normalizeAutoResult(raw: unknown): AutoScheduleResult {
  const source = normalizeRow(raw)
  const assignmentList = normalizeList(source.assignments)
  const unassignedList = normalizeList(source.unassigned)
  const statsSource = isPlainObject(source.stats) ? normalizeRow(source.stats) : source
  return {
    requestId: pickText(source, 'requestId', 'requestNo'),
    assignments: assignmentList.map((item) => ({
      ...item,
      classId: pickText(item, 'classId'),
      className: pickText(item, 'className'),
      classroomId: pickText(item, 'classroomId'),
      classroomName: pickText(item, 'classroomName'),
      timeSlotId: pickText(item, 'timeSlotId'),
      timeSlotCode: pickText(item, 'timeSlotCode'),
      dayOfWeek: pickNumber(item, 'dayOfWeek'),
      sectionStart: pickNumber(item, 'sectionStart'),
      sectionEnd: pickNumber(item, 'sectionEnd'),
      weekStart: pickNumber(item, 'weekStart'),
      weekEnd: pickNumber(item, 'weekEnd'),
      weekPattern: pickText(item, 'weekPattern') || 'ALL',
      scheduleType: pickText(item, 'scheduleType') || 'THEORY'
    })),
    unassigned: unassignedList.map((item) => ({
      ...item,
      classId: pickText(item, 'classId'),
      className: pickText(item, 'className'),
      reason: pickText(item, 'reason', 'message')
    })),
    stats: {
      ...statsSource,
      nodes: pickNumber(statsSource, 'nodes', 'nodeCount'),
      elapsedMs: pickNumber(statsSource, 'elapsedMs', 'elapsed'),
      backtracks: pickNumber(statsSource, 'backtracks', 'backtrackCount'),
      score: pickNumber(statsSource, 'score')
    }
  }
}

export function normalizeTimeSlot(raw: unknown): TeachingTimeSlot {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    slotCode: pickText(source, 'slotCode'),
    dayOfWeek: pickNumber(source, 'dayOfWeek'),
    sectionStart: pickNumber(source, 'sectionStart'),
    sectionEnd: pickNumber(source, 'sectionEnd'),
    startTime: pickText(source, 'startTime'),
    endTime: pickText(source, 'endTime'),
    slotType: pickText(source, 'slotType')
  }
}

export function normalizeClassroomOption(raw: unknown): ClassroomOption {
  const source = normalizeRow(raw)
  const roomNo = pickText(source, 'roomNo')
  return {
    ...source,
    id: pickText(source, 'id'),
    name: pickText(source, 'name', 'roomNo'),
    roomNo,
    buildingId: pickText(source, 'buildingId'),
    buildingName: pickText(source, 'buildingName'),
    roomType: pickText(source, 'roomType'),
    capacity: pickNumber(source, 'capacity'),
    examCapacity: pickNumber(source, 'examCapacity')
  }
}

/** GET /api/teaching/schedules（后端为分页，这里统一拆成数组给页面） */
export function fetchSchedules(query: ScheduleQuery = {}): Promise<ScheduleRow[]> {
  return request<unknown>({ url: '/teaching/schedules', method: 'get', params: query }).then(
    (raw) => normalizePage(raw, normalizeSchedule).records
  )
}

/** GET /api/teaching/schedules/{id} */
export function fetchScheduleDetail(id: string): Promise<ScheduleRow> {
  return request<unknown>({ url: `/teaching/schedules/${id}`, method: 'get' }).then(normalizeSchedule)
}

/** POST /api/teaching/schedules */
export function createSchedule(payload: ScheduleSaveInput): Promise<ScheduleRow> {
  return request<unknown>({ url: '/teaching/schedules', method: 'post', data: toWire(payload) }).then(
    normalizeSchedule
  )
}

/** PUT /api/teaching/schedules/{id} */
export function updateSchedule(id: string, payload: ScheduleSaveInput): Promise<ScheduleRow> {
  return request<unknown>({ url: `/teaching/schedules/${id}`, method: 'put', data: toWire(payload) }).then(
    normalizeSchedule
  )
}

/** DELETE /api/teaching/schedules/{id} */
export function deleteSchedule(id: string): Promise<void> {
  return request<void>({ url: `/teaching/schedules/${id}`, method: 'delete' })
}

/** POST /api/teaching/schedules/batch */
export function batchCreateSchedules(schedules: ScheduleSaveInput[]): Promise<void> {
  return request<void>({ url: '/teaching/schedules/batch', method: 'post', data: toWire({ schedules }) })
}

/** POST /api/teaching/schedules/conflicts（不落库） */
export function detectScheduleConflicts(candidate: ScheduleConflictQuery): Promise<ScheduleConflict[]> {
  return request<unknown>({
    url: '/teaching/schedules/conflicts',
    method: 'post',
    data: toWire(candidate)
  }).then((raw) => {
    const source = normalizeRow(raw)
    const list = source.conflicts ?? source.list ?? raw
    return normalizeList(list).map(normalizeConflict)
  })
}

/** POST /api/teaching/schedules/auto（预览，不落库） */
export function autoSchedule(payload: AutoRequestInput): Promise<AutoScheduleResult> {
  return request<unknown>({ url: '/teaching/schedules/auto', method: 'post', data: toWire(payload) }).then(
    normalizeAutoResult
  )
}

/** POST /api/teaching/schedules/auto-commit（事务落库） */
export function commitAutoSchedule(payload: AutoCommitInput): Promise<unknown> {
  return request<unknown>({
    url: '/teaching/schedules/auto-commit',
    method: 'post',
    data: toWire(payload)
  })
}

/** POST /api/teaching/schedules/publish */
export function publishSchedules(termId: string, classIds?: string[]): Promise<unknown> {
  return request<unknown>({
    url: '/teaching/schedules/publish',
    method: 'post',
    data: toWire({ termId, classIds })
  })
}

/** POST /api/teaching/schedules/unpublish */
export function unpublishSchedules(termId: string): Promise<unknown> {
  return request<unknown>({ url: '/teaching/schedules/unpublish', method: 'post', data: toWire({ termId }) })
}

/** GET /api/teaching/schedules/teacher/{teacherId} */
export function fetchTeacherSchedule(teacherId: string, termId?: string): Promise<ScheduleRow[]> {
  return request<unknown>({
    url: `/teaching/schedules/teacher/${teacherId}`,
    method: 'get',
    params: { termId }
  }).then((raw) => normalizeList(raw).map(normalizeSchedule))
}

/** GET /api/teaching/schedules/classroom/{classroomId} */
export function fetchClassroomSchedule(classroomId: string, termId?: string): Promise<ScheduleRow[]> {
  return request<unknown>({
    url: `/teaching/schedules/classroom/${classroomId}`,
    method: 'get',
    params: { termId }
  }).then((raw) => normalizeList(raw).map(normalizeSchedule))
}

/** GET /api/teaching/schedules/my（当前登录教师/学生课表，只读已发布） */
export function fetchMySchedules(termId?: string): Promise<ScheduleRow[]> {
  return request<unknown>({ url: '/teaching/schedules/my', method: 'get', params: { termId } }).then((raw) =>
    normalizeList(raw).map(normalizeSchedule)
  )
}

/** GET /api/teaching/schedules/publish-status?termId= */
export function fetchSchedulePublishStatus(termId: string): Promise<SchedulePublishStatus> {
  return request<unknown>({
    url: '/teaching/schedules/publish-status',
    method: 'get',
    params: { termId }
  }).then((raw) => {
    const source = normalizeRow(raw)
    return {
      ...source,
      termId: pickText(source, 'termId') || termId,
      totalCount: pickNumber(source, 'totalCount', 'total'),
      publishedCount: pickNumber(source, 'publishedCount', 'published'),
      draftCount: pickNumber(source, 'draftCount', 'draft'),
      unplannedClassCount: pickNumber(source, 'unplannedClassCount', 'unplanned'),
      publishTime: pickText(source, 'publishTime')
    }
  })
}

/** GET /api/teaching/schedules/weeks?termId= */
export function fetchTermWeeks(termId: string): Promise<TermWeekInfo> {
  return request<unknown>({
    url: '/teaching/schedules/weeks',
    method: 'get',
    params: { termId }
  }).then((raw) => {
    const source = normalizeRow(raw)
    const list = Array.isArray(raw)
      ? normalizeList(raw)
      : normalizeList(source.weeks ?? source.weekList ?? source.list ?? raw)
    return {
      termId: pickText(source, 'termId') || termId,
      weeks: list.map((item, index) => ({
        week: pickNumber(item, 'week', 'weekNo', 'index') || index + 1,
        startDate: pickText(item, 'startDate'),
        endDate: pickText(item, 'endDate')
      }))
    }
  })
}

/**
 * GET /api/teaching/schedules/export
 * 导出 CSV（UTF-8 BOM）。后端返回文件流，不能走 http.ts 的 Result 解包，这里用 fetch 直接下载。
 */
export async function exportSchedules(query: ScheduleQuery = {}): Promise<Blob> {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined && value !== null && value !== '') params.set(key, String(value))
  }
  const token = localStorage.getItem(TOKEN_KEY)
  const response = await fetch(`/api/teaching/schedules/export?${params.toString()}`, {
    method: 'GET',
    headers: token ? { Authorization: `Bearer ${token}` } : undefined
  })
  if (!response.ok) {
    let message = '导出失败'
    try {
      const body = (await response.json()) as { message?: string }
      message = body.message || message
    } catch {
      // 文件流场景下错误体可能不是 JSON，忽略即可。
    }
    throw new Error(message)
  }
  return response.blob()
}

// ---------------------------------------------------------------------------
// 4. 调课/停课
// ---------------------------------------------------------------------------

export type AdjustType = 'CHANGE_TIME' | 'CHANGE_ROOM' | 'CHANGE_TEACHER' | 'SUSPEND'
export type ApplyStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN' | 'FINISHED'

export interface AdjustApplyRow {
  id: string
  applyNo: string
  classId: string
  classCode: string
  className: string
  courseId: string
  courseName: string
  scheduleId: string
  adjustType: AdjustType | string
  reason: string
  oldSnapshot: string
  newClassroomId: string
  newClassroomName: string
  newTimeSlotId: string
  newTimeSlotCode: string
  newWeekStart: number
  newWeekEnd: number
  newWeekPattern: string
  newTeacherId: string
  newTeacherName: string
  status: ApplyStatus
  applicantId: string
  applicantName: string
  applyTime: string
  finishTime: string
  comment: string
  remark: string
  [key: string]: unknown
}

export interface AdjustQuery {
  pageNum?: number
  pageSize?: number
  termId?: string
  status?: string
  classId?: string
  applicantId?: string
}

export interface AdjustApplyInput {
  scheduleId: string
  adjustType: string
  reason: string
  newClassroomId?: string
  newTimeSlotId?: string
  newWeekStart?: number
  newWeekEnd?: number
  newWeekPattern?: string
  newTeacherId?: string
  remark?: string
}

export interface AdjustOptions {
  schedules: AdjustScheduleOption[]
  timeSlots: TeachingTimeSlot[]
  classrooms: ClassroomOption[]
  teachers: TeachingOption[]
  [key: string]: unknown
}

export interface AdjustScheduleOption {
  id: string
  className: string
  courseName: string
  timeSlotId: string
  classroomId: string
  dayOfWeek: number
  sectionStart: number
  sectionEnd: number
  weekText: string
  [key: string]: unknown
}

export interface AdjustOldSnapshot {
  scheduleId: string
  timeSlotId: string
  timeSlotCode: string
  classroomId: string
  classroomName: string
  weekStart: number
  weekEnd: number
  weekPattern: string
  scheduleType: string
  teacherIds: string[]
  [key: string]: unknown
}

export function normalizeAdjustApply(raw: unknown): AdjustApplyRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    applyNo: pickText(source, 'applyNo'),
    classId: pickText(source, 'classId'),
    classCode: pickText(source, 'classCode'),
    className: pickText(source, 'className'),
    courseId: pickText(source, 'courseId'),
    courseName: pickText(source, 'courseName'),
    scheduleId: pickText(source, 'scheduleId'),
    adjustType: pickText(source, 'adjustType'),
    reason: pickText(source, 'reason'),
    oldSnapshot:
      typeof source.oldSnapshot === 'string'
        ? source.oldSnapshot
        : source.oldSnapshot
          ? JSON.stringify(source.oldSnapshot)
          : '',
    newClassroomId: pickText(source, 'newClassroomId'),
    newClassroomName: pickText(source, 'newClassroomName'),
    newTimeSlotId: pickText(source, 'newTimeSlotId'),
    newTimeSlotCode: pickText(source, 'newTimeSlotCode'),
    newWeekStart: pickNumber(source, 'newWeekStart'),
    newWeekEnd: pickNumber(source, 'newWeekEnd'),
    newWeekPattern: pickText(source, 'newWeekPattern'),
    newTeacherId: pickText(source, 'newTeacherId'),
    newTeacherName: pickText(source, 'newTeacherName'),
    status: (pickText(source, 'status') || 'PENDING') as ApplyStatus,
    applicantId: pickText(source, 'applicantId'),
    applicantName: pickText(source, 'applicantName', 'applicant'),
    applyTime: pickText(source, 'applyTime'),
    finishTime: pickText(source, 'finishTime'),
    comment: pickText(source, 'comment', 'approveComment', 'rejectReason'),
    remark: pickText(source, 'remark')
  }
}

/** GET /api/teaching/adjusts */
export function fetchAdjustApplies(query: AdjustQuery = {}): Promise<PageResult<AdjustApplyRow>> {
  return request<PageResult<AdjustApplyRow>>({
    url: '/teaching/adjusts',
    method: 'get',
    params: query
  }).then((raw) => normalizePage(raw, normalizeAdjustApply))
}

/** GET /api/teaching/adjusts/{id} */
export function fetchAdjustApplyDetail(id: string): Promise<AdjustApplyRow> {
  return request<unknown>({ url: `/teaching/adjusts/${id}`, method: 'get' }).then(normalizeAdjustApply)
}

/** POST /api/teaching/adjusts */
export function createAdjustApply(payload: AdjustApplyInput): Promise<AdjustApplyRow> {
  return request<unknown>({ url: '/teaching/adjusts', method: 'post', data: toWire(payload) }).then(
    normalizeAdjustApply
  )
}

/** POST /api/teaching/adjusts/{id}/withdraw */
export function withdrawAdjustApply(id: string): Promise<void> {
  return request<void>({ url: `/teaching/adjusts/${id}/withdraw`, method: 'post' })
}

/** POST /api/teaching/adjusts/{id}/approve */
export function approveAdjustApply(id: string, comment?: string): Promise<void> {
  return request<void>({
    url: `/teaching/adjusts/${id}/approve`,
    method: 'post',
    data: toWire({ comment })
  })
}

/** POST /api/teaching/adjusts/{id}/reject */
export function rejectAdjustApply(id: string, reason: string): Promise<void> {
  return request<void>({
    url: `/teaching/adjusts/${id}/reject`,
    method: 'post',
    data: toWire({ reason })
  })
}

/** GET /api/teaching/adjusts/options（可调课程/时间片/教室选项） */
export function fetchAdjustOptions(): Promise<AdjustOptions> {
  return request<unknown>({ url: '/teaching/adjusts/options', method: 'get' }).then((raw) => {
    const source = normalizeRow(raw)
    const schedules = normalizeList(
      source.schedules ?? source.classes ?? source.courseList ?? source.options
    ).map((item) => ({
      ...item,
      id: pickText(item, 'id', 'scheduleId'),
      className: pickText(item, 'className'),
      courseName: pickText(item, 'courseName'),
      timeSlotId: pickText(item, 'timeSlotId'),
      classroomId: pickText(item, 'classroomId'),
      dayOfWeek: pickNumber(item, 'dayOfWeek'),
      sectionStart: pickNumber(item, 'sectionStart'),
      sectionEnd: pickNumber(item, 'sectionEnd'),
      weekText: pickText(item, 'weekText', 'weeks')
    }))
    return {
      ...source,
      schedules,
      timeSlots: normalizeList(source.timeSlots).map(normalizeTimeSlot),
      classrooms: normalizeList(source.classrooms).map(normalizeClassroomOption),
      teachers: normalizeList(source.teachers).map((item) => ({
        id: pickText(item, 'id'),
        name: pickText(item, 'name', 'teacherName'),
        code: pickText(item, 'code', 'teacherNo')
      }))
    }
  })
}

// ---------------------------------------------------------------------------
// 5. 教室借用
// ---------------------------------------------------------------------------

export interface BorrowItemRow {
  id: string
  borrowId: string
  classroomId: string
  classroomName: string
  borrowDate: string
  startSection: number
  endSection: number
  startTime: string
  endTime: string
  remark: string
  [key: string]: unknown
}

export interface BorrowRow {
  id: string
  applyNo: string
  applicantId: string
  applicantName: string
  deptId: string
  deptName: string
  purpose: string
  expectedPeople: number
  contactPhone: string
  status: ApplyStatus
  applyTime: string
  finishTime: string
  remark: string
  items: BorrowItemRow[]
  [key: string]: unknown
}

export interface BorrowQuery {
  pageNum?: number
  pageSize?: number
  termId?: string
  status?: string
  applicantId?: string
  classroomId?: string
}

export interface BorrowItemInput {
  classroomId: string
  borrowDate: string
  startSection: number
  endSection: number
  remark?: string
}

export interface BorrowSaveInput {
  purpose: string
  expectedPeople: number
  contactPhone: string
  items: BorrowItemInput[]
  remark?: string
}

export interface BorrowConflict {
  type: string
  classroomId: string
  classroomName: string
  borrowDate: string
  startSection: number
  endSection: number
  message: string
  [key: string]: unknown
}

export interface ClassroomUsageRow {
  classroomId: string
  classroomName: string
  usageDate: string
  startSection: number
  endSection: number
  occupyType: string
  refNo: string
  title: string
  applicantName: string
  [key: string]: unknown
}

export interface AvailableClassroomQuery {
  termId?: string
  borrowDate: string
  startSection: number
  endSection: number
}

export interface ClassroomUsageQuery {
  termId?: string
  classroomId?: string
  startDate?: string
  endDate?: string
}

export function normalizeBorrowItem(raw: unknown): BorrowItemRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    borrowId: pickText(source, 'borrowId'),
    classroomId: pickText(source, 'classroomId'),
    classroomName: pickText(source, 'classroomName'),
    borrowDate: pickText(source, 'borrowDate'),
    startSection: pickNumber(source, 'startSection'),
    endSection: pickNumber(source, 'endSection'),
    startTime: pickText(source, 'startTime'),
    endTime: pickText(source, 'endTime'),
    remark: pickText(source, 'remark')
  }
}

export function normalizeBorrow(raw: unknown): BorrowRow {
  const source = normalizeRow(raw)
  const items = normalizeList(source.items).map(normalizeBorrowItem)
  return {
    ...source,
    id: pickText(source, 'id'),
    applyNo: pickText(source, 'applyNo'),
    applicantId: pickText(source, 'applicantId'),
    applicantName: pickText(source, 'applicantName', 'applicant'),
    deptId: pickText(source, 'deptId'),
    deptName: pickText(source, 'deptName'),
    purpose: pickText(source, 'purpose'),
    expectedPeople: pickNumber(source, 'expectedPeople'),
    contactPhone: pickText(source, 'contactPhone'),
    status: (pickText(source, 'status') || 'PENDING') as ApplyStatus,
    applyTime: pickText(source, 'applyTime'),
    finishTime: pickText(source, 'finishTime'),
    remark: pickText(source, 'remark'),
    items
  }
}

export function normalizeBorrowConflict(raw: unknown): BorrowConflict {
  const source = normalizeRow(raw)
  return {
    ...source,
    type: pickText(source, 'type'),
    classroomId: pickText(source, 'classroomId'),
    classroomName: pickText(source, 'classroomName'),
    borrowDate: pickText(source, 'borrowDate'),
    startSection: pickNumber(source, 'startSection'),
    endSection: pickNumber(source, 'endSection'),
    message: pickText(source, 'message', 'description')
  }
}

export function normalizeClassroomUsage(raw: unknown): ClassroomUsageRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    classroomId: pickText(source, 'classroomId'),
    classroomName: pickText(source, 'classroomName'),
    usageDate: pickText(source, 'usageDate', 'date', 'borrowDate'),
    startSection: pickNumber(source, 'startSection'),
    endSection: pickNumber(source, 'endSection'),
    occupyType: pickText(source, 'occupyType', 'type'),
    refNo: pickText(source, 'refNo', 'applyNo'),
    title: pickText(source, 'title', 'courseName', 'purpose'),
    applicantName: pickText(source, 'applicantName')
  }
}

/** GET /api/teaching/borrows */
export function fetchBorrows(query: BorrowQuery = {}): Promise<PageResult<BorrowRow>> {
  return request<PageResult<BorrowRow>>({
    url: '/teaching/borrows',
    method: 'get',
    params: query
  }).then((raw) => normalizePage(raw, normalizeBorrow))
}

/** GET /api/teaching/borrows/{id} */
export function fetchBorrowDetail(id: string): Promise<BorrowRow> {
  return request<unknown>({ url: `/teaching/borrows/${id}`, method: 'get' }).then(normalizeBorrow)
}

/** POST /api/teaching/borrows */
export function createBorrow(payload: BorrowSaveInput): Promise<BorrowRow> {
  return request<unknown>({ url: '/teaching/borrows', method: 'post', data: toWire(payload) }).then(
    normalizeBorrow
  )
}

/** POST /api/teaching/borrows/{id}/withdraw */
export function withdrawBorrow(id: string): Promise<void> {
  return request<void>({ url: `/teaching/borrows/${id}/withdraw`, method: 'post' })
}

/** POST /api/teaching/borrows/{id}/approve */
export function approveBorrow(id: string, comment?: string): Promise<void> {
  return request<void>({
    url: `/teaching/borrows/${id}/approve`,
    method: 'post',
    data: toWire({ comment })
  })
}

/** POST /api/teaching/borrows/{id}/reject */
export function rejectBorrow(id: string, reason: string): Promise<void> {
  return request<void>({
    url: `/teaching/borrows/${id}/reject`,
    method: 'post',
    data: toWire({ reason })
  })
}

/** POST /api/teaching/borrows/conflicts（不落库） */
export function detectBorrowConflicts(items: BorrowItemInput[]): Promise<BorrowConflict[]> {
  return request<unknown>({
    url: '/teaching/borrows/conflicts',
    method: 'post',
    data: toWire({ items })
  }).then((raw) => {
    const source = normalizeRow(raw)
    const list = source.conflicts ?? source.list ?? raw
    return normalizeList(list).map(normalizeBorrowConflict)
  })
}

/** GET /api/teaching/borrows/usage（使用日历） */
export function fetchClassroomUsage(query: ClassroomUsageQuery): Promise<ClassroomUsageRow[]> {
  return request<unknown>({
    url: '/teaching/borrows/usage',
    method: 'get',
    params: query
  }).then((raw) => normalizeList(raw).map(normalizeClassroomUsage))
}

/** GET /api/teaching/borrows/available（某日某节次可用教室） */
export function fetchAvailableClassrooms(
  query: AvailableClassroomQuery
): Promise<ClassroomOption[]> {
  return request<unknown>({
    url: '/teaching/borrows/available',
    method: 'get',
    params: query
  }).then((raw) => normalizeList(raw).map(normalizeClassroomOption))
}