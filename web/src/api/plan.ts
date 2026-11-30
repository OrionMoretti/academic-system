/**
 * 模块 2「培养方案」接口封装（/api/plan/programs）。
 *
 * 后端约定：
 * - 列表行返回 camelCase；详情 GET /{id} 使用 SELECT p.*，因此同时含 snake_case 与
 *   少量 camelCase 别名，页面统一通过 normalizeProgram 归一化后再使用；
 * - 响应中的 ID / 学分 / 时间均为字符串；
 * - 请求体中的 Long/Integer 字段必须发 JSON 数字（后端 ((Number) v).longValue()）。
 */
import { request } from './http'

/** 方案状态。 */
export type ProgramStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED'

/** 培养方案列表行（分页结果元素，字段为后端别名 camelCase）。 */
export interface ProgramRow {
  id: string
  programCode?: string
  programName?: string
  majorId?: string
  majorName?: string
  directionId?: string
  directionName?: string
  gradeYear?: string
  studyForm?: string
  versionNo?: string
  totalCredits?: string
  durationYears?: string
  status?: ProgramStatus
  effectiveTermId?: string
  effectiveTermName?: string
  publishedTime?: string
  deptId?: string
  deptName?: string
  [key: string]: unknown
}

/** 归一化后的方案信息（列表行与详情通用）。 */
export interface ProgramSummary {
  id: string
  programCode: string
  programName: string
  majorId: string
  majorName: string
  directionId: string
  directionName: string
  gradeYear: string
  studyForm: string
  versionNo: string
  totalCredits: string
  durationYears: string
  status: ProgramStatus
  effectiveTermId: string
  effectiveTermName: string
  publishedTime: string
  deptId: string
  deptName: string
  remark: string
  courseCount: string
  requirementCount: string
}

/** 培养方案分页查询参数。 */
export interface ProgramQuery {
  pageNum?: number
  pageSize?: number
  keyword?: string
  status?: string
  majorId?: string
  gradeYear?: string
  studyForm?: string
  deptId?: string
}

/** 分页结果（与后端 PageResult 对齐）。 */
export interface PlanPage<T> {
  records: T[]
  total: string
  pageNum: string
  pageSize: string
}

/** 归一化工具：兼容 snake_case（详情）与 camelCase（列表）。 */
function text(value: unknown): string {
  if (value === null || value === undefined) return ''
  return String(value)
}

function pick(source: Record<string, unknown>, ...keys: string[]): string {
  for (const key of keys) {
    const value = source[key]
    if (value !== null && value !== undefined && value !== '') return String(value)
  }
  return ''
}

/** 将后端返回的列表行 / 详情统一成 ProgramSummary。 */
export function normalizeProgram(raw: Record<string, unknown> | null | undefined): ProgramSummary {
  const source = raw ?? {}
  const status = pick(source, 'status') as ProgramStatus | ''
  return {
    id: text(source.id),
    programCode: pick(source, 'programCode', 'program_code'),
    programName: pick(source, 'programName', 'program_name'),
    majorId: pick(source, 'majorId', 'major_id'),
    majorName: pick(source, 'majorName'),
    directionId: pick(source, 'directionId', 'direction_id'),
    directionName: pick(source, 'directionName'),
    gradeYear: pick(source, 'gradeYear', 'grade_year'),
    studyForm: pick(source, 'studyForm', 'study_form'),
    versionNo: pick(source, 'versionNo', 'version_no'),
    totalCredits: pick(source, 'totalCredits', 'total_credits'),
    durationYears: pick(source, 'durationYears', 'duration_years'),
    status: status === 'PUBLISHED' || status === 'ARCHIVED' ? status : 'DRAFT',
    effectiveTermId: pick(source, 'effectiveTermId', 'effective_term_id'),
    effectiveTermName: pick(source, 'effectiveTermName'),
    publishedTime: pick(source, 'publishedTime', 'published_time'),
    deptId: pick(source, 'deptId', 'dept_id'),
    deptName: pick(source, 'deptName'),
    remark: pick(source, 'remark'),
    courseCount: pick(source, 'courseCount'),
    requirementCount: pick(source, 'requirementCount')
  }
}

/** 分页查询培养方案。 */
export function fetchPrograms(query: ProgramQuery = {}): Promise<PlanPage<ProgramRow>> {
  return request<PlanPage<ProgramRow>>({ url: '/plan/programs', method: 'get', params: query })
}

/** 方案详情（原始结构，使用前先 normalizeProgram）。 */
export function fetchProgramDetail(id: string): Promise<Record<string, unknown>> {
  return request<Record<string, unknown>>({ url: `/plan/programs/${id}`, method: 'get' })
}

/** 新建方案请求体。 */
export interface ProgramCreatePayload {
  majorId: number
  gradeYear: number
  studyForm: string
  directionId?: number
  programName?: string
  totalCredits?: number
  durationYears?: number
  deptId?: number
  remark?: string
}

/** 新建方案（DRAFT）。 */
export function createProgram(payload: ProgramCreatePayload): Promise<Record<string, unknown>> {
  return request<Record<string, unknown>>({ url: '/plan/programs', method: 'post', data: payload })
}

/** 编辑方案基础信息（仅 DRAFT）。 */
export interface ProgramUpdatePayload {
  programName?: string
  directionId?: number | null
  totalCredits?: number
  durationYears?: number
  remark?: string
}

export function updateProgram(
  id: string,
  payload: ProgramUpdatePayload
): Promise<Record<string, unknown>> {
  return request<Record<string, unknown>>({
    url: `/plan/programs/${id}`,
    method: 'put',
    data: payload
  })
}

/** 删除草稿方案。 */
export function deleteProgram(id: string): Promise<void> {
  return request<void>({ url: `/plan/programs/${id}`, method: 'delete' })
}

/** 复制方案为新版本（返回新方案详情）。 */
export function copyProgram(id: string): Promise<Record<string, unknown>> {
  return request<Record<string, unknown>>({ url: `/plan/programs/${id}/copy`, method: 'post' })
}

/** 校验结果。 */
export interface PlanValidation {
  valid: boolean
  errors: string[]
  warnings: string[]
}

function stringList(value: unknown): string[] {
  if (!Array.isArray(value)) return []
  return value.map((item) => String(item))
}

/** 方案完整性校验（发布前调用）。 */
export async function validateProgram(id: string): Promise<PlanValidation> {
  const raw = await request<Record<string, unknown>>({
    url: `/plan/programs/${id}/validate`,
    method: 'post'
  })
  const errors = stringList(raw.errors)
  const warnings = stringList(raw.warnings)
  return {
    valid: Boolean(raw.valid) && errors.length === 0,
    errors,
    warnings
  }
}

/** 发布方案；effectiveTermId 省略时后端使用当前学期。 */
export function publishProgram(
  id: string,
  effectiveTermId?: string
): Promise<Record<string, unknown>> {
  const data = effectiveTermId ? { effectiveTermId: Number(effectiveTermId) } : {}
  return request<Record<string, unknown>>({
    url: `/plan/programs/${id}/publish`,
    method: 'post',
    data
  })
}

/** 归档已发布方案。 */
export function archiveProgram(id: string): Promise<Record<string, unknown>> {
  return request<Record<string, unknown>>({ url: `/plan/programs/${id}/archive`, method: 'post' })
}

/** 方案课程行（GET /{id}/courses）。 */
export interface ProgramCourse {
  programCourseId: string
  courseId: string
  courseCode: string
  courseName: string
  termNo: string | number
  categoryId: string
  categoryName: string
  credit: string
  totalHours?: string
  theoryHours?: string
  experimentHours?: string
  practiceHours?: string
  assessType?: string
  courseAttr?: string
  sortNo?: string | number
  remark?: string
  scoreMode?: string
}

/** 新增方案课程请求体。 */
export interface ProgramCourseCreatePayload {
  courseId: number
  categoryId: number
  termNo: number
  credit?: number
  totalHours?: number
  theoryHours?: number
  experimentHours?: number
  practiceHours?: number
  assessType?: string
  courseAttr?: string
  sortNo?: number
  remark?: string
}

/** 修改方案课程请求体（后端仅接受以下字段）。 */
export interface ProgramCourseUpdatePayload {
  termNo?: number
  categoryId?: number
  credit?: number
  courseAttr?: string
  sortNo?: number
  remark?: string
}

export function fetchProgramCourses(id: string): Promise<ProgramCourse[]> {
  return request<ProgramCourse[]>({ url: `/plan/programs/${id}/courses`, method: 'get' })
}

export function addProgramCourse(
  id: string,
  payload: ProgramCourseCreatePayload
): Promise<ProgramCourse> {
  return request<ProgramCourse>({
    url: `/plan/programs/${id}/courses`,
    method: 'post',
    data: payload
  })
}

export function updateProgramCourse(
  id: string,
  programCourseId: string,
  payload: ProgramCourseUpdatePayload
): Promise<ProgramCourse> {
  return request<ProgramCourse>({
    url: `/plan/programs/${id}/courses/${programCourseId}`,
    method: 'put',
    data: payload
  })
}

export function deleteProgramCourse(id: string, programCourseId: string): Promise<void> {
  return request<void>({
    url: `/plan/programs/${id}/courses/${programCourseId}`,
    method: 'delete'
  })
}

/** 分类学分要求行（GET /{id}/requirements）。 */
export interface ProgramRequirement {
  id?: string
  categoryId: string
  categoryCode?: string
  categoryName?: string
  categoryType?: string
  level?: string | number
  requiredCredits: string
  electiveCredits?: string
  remark?: string
}

/** 保存分类学分要求的请求元素。 */
export interface RequirementInput {
  categoryId: number
  requiredCredits: number
  electiveCredits?: number
  remark?: string
}

export function fetchProgramRequirements(id: string): Promise<ProgramRequirement[]> {
  return request<ProgramRequirement[]>({
    url: `/plan/programs/${id}/requirements`,
    method: 'get'
  })
}

/** 覆盖式保存分类学分要求（后端会校验合计 == 方案总学分）。 */
export function saveProgramRequirements(
  id: string,
  items: RequirementInput[]
): Promise<{ items?: ProgramRequirement[]; total?: string }> {
  return request<{ items?: ProgramRequirement[]; total?: string }>({
    url: `/plan/programs/${id}/requirements`,
    method: 'put',
    data: items
  })
}

/** 方案先修关系行（GET /{id}/prerequisites）。 */
export interface ProgramPrerequisite {
  id: string
  programCourseId: string
  courseCode: string
  courseName: string
  preProgramCourseId: string
  preCourseCode: string
  preCourseName: string
  minScore?: string
  allowConcurrent?: number | string
}

/** 新增先修关系请求体。 */
export interface PrerequisiteInput {
  programCourseId: number
  preProgramCourseId: number
  minScore?: number
  allowConcurrent?: number
}

export function fetchProgramPrerequisites(id: string): Promise<ProgramPrerequisite[]> {
  return request<ProgramPrerequisite[]>({
    url: `/plan/programs/${id}/prerequisites`,
    method: 'get'
  })
}

export function addProgramPrerequisite(
  id: string,
  payload: PrerequisiteInput
): Promise<ProgramPrerequisite> {
  return request<ProgramPrerequisite>({
    url: `/plan/programs/${id}/prerequisites`,
    method: 'post',
    data: payload
  })
}

export function deleteProgramPrerequisite(id: string, prerequisiteId: string): Promise<void> {
  return request<void>({
    url: `/plan/programs/${id}/prerequisites/${prerequisiteId}`,
    method: 'delete'
  })
}

/** 课程替代规则行（GET /{id}/substitutions，只读展示）。 */
export interface ProgramSubstitution {
  id?: string
  sourceCategoryId: string
  sourceCategoryName?: string
  targetCategoryId: string
  targetCategoryName?: string
  maxCredits?: string
  effectiveTermId?: string
  status?: number | string
  remark?: string
}

export function fetchProgramSubstitutions(id: string): Promise<ProgramSubstitution[]> {
  return request<ProgramSubstitution[]>({
    url: `/plan/programs/${id}/substitutions`,
    method: 'get'
  })
}

/** 覆盖式保存课程替代规则（当前页面不提供编辑入口，保留接口能力）。 */
export interface SubstitutionInput {
  sourceCategoryId: number
  targetCategoryId: number
  maxCredits?: number
  effectiveTermId?: number | null
  status?: number
  remark?: string
}

export function saveProgramSubstitutions(
  id: string,
  items: SubstitutionInput[]
): Promise<{ items?: ProgramSubstitution[]; maxCredits?: string }> {
  return request<{ items?: ProgramSubstitution[]; maxCredits?: string }>({
    url: `/plan/programs/${id}/substitutions`,
    method: 'put',
    data: items
  })
}

/** 有效方案（供其它模块调用，这里保留封装）。 */
export function fetchEffectiveProgram(params: {
  majorId: string
  gradeYear: string
  directionId?: string
  studyForm?: string
}): Promise<Record<string, unknown>> {
  return request<Record<string, unknown>>({
    url: '/plan/programs/effective',
    method: 'get',
    params
  })
}