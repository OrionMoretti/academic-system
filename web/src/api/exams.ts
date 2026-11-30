/**
 * 模块 6「考试与统考」接口封装。
 *
 * 约定说明：
 * 1. 后端统一返回 Result<T>，http.ts 的 request 已解包出 data，因此这里拿到的就是业务数据；
 * 2. 后端 Jackson 把 Long / BigDecimal 全部序列化为字符串，前端 ID、分数、统计数量统一按 string 接收；
 * 3. 分页统一返回 PageResult，total / pageNum / pageSize 同样是字符串；
 * 4. CSV 导出接口返回的是二进制流而非 Result，因此用独立的 fetchBlob 走原生 fetch，避免被 axios 拦截器误判。
 */
import { request, TOKEN_KEY } from './http'
import type { PageResult } from './base'

export type { PageResult }

/** 考试类型：期末 / 补考 / 缓考 / 统考 */
export type ExamType = 'FINAL' | 'MAKEUP' | 'DELAYED' | 'UNIFIED'
/** 考试状态：草稿 / 已发布 / 已结束 / 已取消 */
export type ExamStatus = 'DRAFT' | 'PUBLISHED' | 'FINISHED' | 'CANCELED'
/** 监考角色：主监考 / 监考 */
export type InvigilatorRole = 'CHIEF' | 'INVIGILATOR'
/** 补缓考申请类型：补考 / 缓考 */
export type SpecialApplyType = 'MAKEUP' | 'DELAY'
/** 补缓考申请状态：待审核 / 已通过 / 已驳回 / 已撤回 */
export type SpecialApplyStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
/** 统考成绩类型：计算机等级 / 英语等级 / 其他 */
export type UnifiedExamType = 'COMPUTER_LEVEL' | 'ENGLISH_LEVEL' | 'OTHER'
/** 统考成绩状态：有效 / 无效 */
export type UnifiedScoreStatus = 'VALID' | 'INVALID'

/** 考试列表 / 详情行（列表与详情共用大部分字段） */
export interface ExamRow {
  id: string
  examNo: string
  termId: string
  classId: string
  courseId: string
  examType: ExamType
  examName: string
  examDate: string
  startTime: string
  endTime: string
  durationMinutes: number | string
  seatCount: number | string
  status: ExamStatus
  publishTime: string
  remark: string
  classCode: string
  className?: string
  termCode?: string
  courseCode?: string
  courseName: string
  studentCount: string
  roomCount: string
  invigilatorCount: string
}

/** 考场行 */
export interface ExamRoom {
  id: string
  examId?: string
  classroomId: string
  seatCount: number | string
  roomOrder: number | string
  remark?: string
  roomNo: string
  capacity: number | string
  buildingName: string
}

/** 监考行 */
export interface ExamInvigilator {
  id: string
  examId?: string
  roomId: string
  teacherId: string
  role: InvigilatorRole
  remark?: string
  teacherNo: string
  teacherName: string
  roomNo: string
}

/** 考试详情：在列表行基础上补充学期编码、班级名称、考场与监考明细 */
export interface ExamDetail extends ExamRow {
  rooms: ExamRoom[]
  invigilators: ExamInvigilator[]
}

/** 考生行 */
export interface ExamStudentRow {
  id: string
  examId: string
  roomId: string
  studentId: string
  seatNo: string
  admissionNo: string
  examStatus: string
  score: string
  studentNo: string
  studentName: string
  roomNo: string
}

/** 考试分页查询条件 */
export interface ExamQuery {
  termId?: string
  examType?: string
  status?: string
  keyword?: string
  pageNum?: number
  pageSize?: number
}

/** 新建 / 编辑考试的考场入参 */
export interface ExamRoomInput {
  classroomId: string
  seatCount?: number
  roomOrder?: number
  remark?: string
}

/** 新建 / 编辑考试的监考入参 */
export interface ExamInvigilatorInput {
  roomId: string
  teacherId: string
  role: InvigilatorRole
  remark?: string
}

/** 新建 / 编辑考试入参（日期 yyyy-MM-dd，时间 HH:mm） */
export interface ExamSaveInput {
  termId: string
  classId?: string
  courseId?: string
  examType: ExamType
  examName: string
  examDate: string
  startTime: string
  endTime: string
  durationMinutes?: number
  remark?: string
  rooms?: ExamRoomInput[]
  invigilators?: ExamInvigilatorInput[]
}

/** 考生分页查询条件 */
export interface ExamStudentQuery {
  roomId?: string
  keyword?: string
  pageNum?: number
  pageSize?: number
}

/** 自动排座结果 */
export interface SeatingResult {
  examId: string
  seated: number | string
  rooms: number | string
}

/** 冲突检测入参（日期 yyyy-MM-dd，时间 HH:mm） */
export interface ExamConflictQuery {
  examId?: string
  termId?: string
  classId?: string
  examDate: string
  startTime: string
  endTime: string
  classroomIds?: string[]
  invigilatorIds?: string[]
}

/** 单条冲突明细（不同维度字段不同，统一用可选字段承载） */
export interface ExamConflictItem {
  examId?: string
  examNo?: string
  examName?: string
  examDate?: string
  startTime?: string
  endTime?: string
  classroomId?: string
  roomNo?: string
  teacherId?: string
  teacherName?: string
  classId?: string
  classCode?: string
  className?: string
  courseName?: string
  weekStart?: number | string
  weekEnd?: number | string
  weekPattern?: string
  [key: string]: unknown
}

/** 冲突检测结果：conflict 为 true 时四类明细可能存在 */
export interface ExamConflictResult {
  conflict: boolean
  studentConflicts: ExamConflictItem[]
  roomConflicts: ExamConflictItem[]
  invigilatorConflicts: ExamConflictItem[]
  teachingConflicts: ExamConflictItem[]
}

/** 我的考试（学生端） */
export interface MyExamRow {
  id: string
  examNo: string
  examName: string
  examType: ExamType
  examDate: string
  startTime: string
  endTime: string
  status: ExamStatus
  seatNo: string
  admissionNo: string
  examStatus: string
  /** 考试安排接口的「我的考试」不返回成绩，成绩以成绩模块为准 */
  score?: string
  roomNo: string
  buildingName: string
  courseName: string
}

/** 我的监考（教师端） */
export interface MyInvigilationRow {
  id: string
  examNo: string
  examName: string
  examType: ExamType
  examDate: string
  startTime: string
  endTime: string
  status: ExamStatus
  role: InvigilatorRole
  roomNo: string
  buildingName: string
  courseName: string
}

/** 考试统计：各状态数量与考场总数（数量为后端 Long，按字符串接收） */
export interface ExamStatistics {
  termId: string
  total: string
  published: string
  draft: string
  roomCount: string
}

/** 考试安排可选教学班 */
export interface ExamClassOption {
  id: string
  classCode: string
  className: string
  courseName: string
}

/** 考试安排可选教室 */
export interface ExamClassroomOption {
  id: string
  roomNo: string
  capacity: number | string
  buildingName: string
}

/** 考试安排可选教师 */
export interface ExamTeacherOption {
  id: string
  teacherNo: string
  teacherName: string
}

/** 学生端补考可报课程（来源为上一学期不及格成绩） */
export interface SpecialEligibleMakeup {
  gradeId: string
  classId: string
  termId: string
  totalScore: string
  classCode: string
  courseId: string
  courseCode: string
  courseName: string
  credit: string
  isPublicBasic: string
  [key: string]: unknown
}

/** 学生端缓考可报考试（来源为已发布期末考试） */
export interface SpecialEligibleDelay {
  examId: string
  examNo: string
  examName: string
  examDate: string
  startTime: string
  endTime: string
  classId: string
  classCode: string
  courseName: string
  daysLeft: number | string
  [key: string]: unknown
}

/** 补缓考申请分页行 */
export interface SpecialApplyRow {
  id: string
  applyNo: string
  studentId: string
  classId: string
  termId: string
  applyType: SpecialApplyType
  reason: string
  status: SpecialApplyStatus
  examId: string
  applyTime: string
  auditTime: string
  auditBy: string
  auditComment: string
  studentNo: string
  studentName: string
  classCode: string
  courseName: string
  examName: string
}

/** 补缓考申请详情（后端返回表字段原始命名，已在前端统一转驼峰） */
export interface SpecialApplyDetail extends SpecialApplyRow {
  attachmentFileId?: string
  finishTime?: string
  remark?: string
}

/** 补缓考分页查询条件 */
export interface SpecialApplyQuery {
  applyType?: string
  status?: string
  keyword?: string
  pageNum?: number
  pageSize?: number
}

/** 补缓考统计 */
export interface SpecialStatistics {
  termId: string
  makeupPending: string
  delayPending: string
}

/** 补缓考申请入参 */
export interface SpecialApplyInput {
  classId: string
  termId: string
  applyType: SpecialApplyType
  examId?: string
  reason: string
  attachmentFileId?: string
}

/** 补缓考审核入参 */
export interface SpecialAuditInput {
  decision: 'APPROVE' | 'REJECT'
  comment: string
  examId?: string
}

/** 统考成绩行 */
export interface UnifiedScoreRow {
  id: string
  studentId: string
  studentNo: string
  studentName: string
  examType: UnifiedExamType
  examName: string
  examDate: string
  score: string
  levelResult: string
  certificateNo: string
  source: string
  status: UnifiedScoreStatus
  remark: string
}

/** 统考成绩详情 */
export interface UnifiedScoreDetail extends UnifiedScoreRow {
  [key: string]: unknown
}

/** 统考成绩分页查询条件 */
export interface UnifiedScoreQuery {
  examType?: string
  keyword?: string
  studentId?: string
  pageNum?: number
  pageSize?: number
}

/** 统考成绩新增 / 编辑入参（score 为 BigDecimal，使用字符串传输） */
export interface UnifiedScoreSaveInput {
  id?: string
  studentId: string
  examType: UnifiedExamType
  examName: string
  examDate?: string
  score?: string
  levelResult?: string
  certificateNo?: string
  remark?: string
}

/** 学生端统考成绩 */
export interface MyUnifiedScoreRow {
  id: string
  examType: UnifiedExamType
  examName: string
  examDate: string
  score: string
  levelResult: string
  certificateNo: string
  status: UnifiedScoreStatus
}

/** CSV 导入结果 */
export interface UnifiedImportResult {
  success: number
  updated: number
  errors: Array<{ line: number; message: string }>
}

/** 考试类型中文标签 */
export const EXAM_TYPE_LABELS: Record<ExamType, string> = {
  FINAL: '期末考试',
  MAKEUP: '补考',
  DELAYED: '缓考',
  UNIFIED: '统考'
}

/** 考试状态中文标签 */
export const EXAM_STATUS_LABELS: Record<ExamStatus, string> = {
  DRAFT: '草稿',
  PUBLISHED: '已发布',
  FINISHED: '已结束',
  CANCELED: '已取消'
}

/** 监考角色中文标签 */
export const INVIGILATOR_ROLE_LABELS: Record<InvigilatorRole, string> = {
  CHIEF: '主监考',
  INVIGILATOR: '监考'
}

/** 补缓考申请类型中文标签 */
export const SPECIAL_TYPE_LABELS: Record<SpecialApplyType, string> = {
  MAKEUP: '补考',
  DELAY: '缓考'
}

/** 补缓考申请状态中文标签 */
export const SPECIAL_STATUS_LABELS: Record<SpecialApplyStatus, string> = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  WITHDRAWN: '已撤回'
}

/** 统考类型中文标签 */
export const UNIFIED_EXAM_TYPE_LABELS: Record<UnifiedExamType, string> = {
  COMPUTER_LEVEL: '计算机等级',
  ENGLISH_LEVEL: '英语等级',
  OTHER: '其他'
}

/** 统考成绩状态中文标签 */
export const UNIFIED_SCORE_STATUS_LABELS: Record<UnifiedScoreStatus, string> = {
  VALID: '有效',
  INVALID: '无效'
}

/** 考生考试状态中文标签 */
export const EXAM_STUDENT_STATUS_LABELS: Record<string, string> = {
  NORMAL: '正常',
  ABSENT: '旷考',
  DELAYED: '缓考',
  CHEAT: '作弊'
}

/** 统考成绩来源中文标签 */
export const UNIFIED_SOURCE_LABELS: Record<string, string> = {
  MANUAL: '手工录入',
  IMPORT: '批量导入',
  EXTERNAL: '外部系统'
}

/** 把 snake_case 键名转成 camelCase，用于详情接口的原始字段 */
function toCamelKey(key: string): string {
  return key.replace(/_([a-z0-9])/g, (_match, char: string) => char.toUpperCase())
}

/** 递归转换对象的键名（数组逐项处理），值保持不变 */
function camelizeRow(raw: unknown): Record<string, unknown> {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return {}
  const result: Record<string, unknown> = {}
  for (const [key, value] of Object.entries(raw as Record<string, unknown>)) {
    const nextKey = toCamelKey(key)
    if (Array.isArray(value)) {
      result[nextKey] = value.map((item) => camelizeRow(item))
    } else if (value && typeof value === 'object') {
      result[nextKey] = camelizeRow(value)
    } else {
      result[nextKey] = value
    }
  }
  return result
}

/** 原生 fetch 下载二进制流（CSV 导出），后端返回非 2xx 时尽量提取业务提示 */
async function fetchBlob(path: string, params: Record<string, string | undefined> = {}): Promise<Blob> {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      query.append(key, value)
    }
  })
  const suffix = query.toString() ? `?${query.toString()}` : ''
  const response = await fetch(`/api${path}${suffix}`, {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${localStorage.getItem(TOKEN_KEY) || ''}`
    }
  })
  if (!response.ok) {
    let message = '文件下载失败'
    try {
      const body = (await response.json()) as { message?: string }
      if (body && body.message) message = body.message
    } catch {
      // 文件流无法解析成 JSON 时使用默认提示
    }
    throw new Error(message)
  }
  return response.blob()
}

/* ============================ 考试安排 ============================ */

/** GET /api/exams 考试分页 */
export function fetchExams(query: ExamQuery = {}): Promise<PageResult<ExamRow>> {
  return request<PageResult<ExamRow>>({ url: '/exams', method: 'get', params: query })
}

/** GET /api/exams/{id} 考试详情（含考场、监考明细） */
export function fetchExamDetail(id: string): Promise<ExamDetail> {
  return request<ExamDetail>({ url: `/exams/${id}`, method: 'get' })
}

/** POST /api/exams 新建考试 */
export function createExam(payload: ExamSaveInput): Promise<string> {
  return request<string>({ url: '/exams', method: 'post', data: payload })
}

/** PUT /api/exams/{id} 编辑考试 */
export function updateExam(id: string, payload: ExamSaveInput): Promise<void> {
  return request<void>({ url: `/exams/${id}`, method: 'put', data: payload })
}

/** DELETE /api/exams/{id} 删除考试（仅草稿可删） */
export function deleteExam(id: string): Promise<void> {
  return request<void>({ url: `/exams/${id}`, method: 'delete' })
}

/** POST /api/exams/{id}/publish 发布考试 */
export function publishExam(id: string): Promise<void> {
  return request<void>({ url: `/exams/${id}/publish`, method: 'post' })
}

/** POST /api/exams/{id}/cancel 取消考试 */
export function cancelExam(id: string): Promise<void> {
  return request<void>({ url: `/exams/${id}/cancel`, method: 'post' })
}

/** GET /api/exams/{id}/rooms 考场列表 */
export function fetchExamRooms(id: string): Promise<ExamRoom[]> {
  return request<ExamRoom[]>({ url: `/exams/${id}/rooms`, method: 'get' })
}

/** PUT /api/exams/{id}/rooms 保存考场 */
export function saveExamRooms(id: string, rooms: ExamRoomInput[]): Promise<void> {
  return request<void>({ url: `/exams/${id}/rooms`, method: 'put', data: { rooms } })
}

/** GET /api/exams/{id}/invigilators 监考列表 */
export function fetchExamInvigilators(id: string): Promise<ExamInvigilator[]> {
  return request<ExamInvigilator[]>({ url: `/exams/${id}/invigilators`, method: 'get' })
}

/** PUT /api/exams/{id}/invigilators 保存监考 */
export function saveExamInvigilators(id: string, invigilators: ExamInvigilatorInput[]): Promise<void> {
  return request<void>({ url: `/exams/${id}/invigilators`, method: 'put', data: { invigilators } })
}

/** POST /api/exams/{id}/students/sync 从选课名单同步考生，返回新增人数 */
export function syncExamStudents(id: string): Promise<number> {
  return request<number>({ url: `/exams/${id}/students/sync`, method: 'post' })
}

/** GET /api/exams/{id}/students 考生分页 */
export function fetchExamStudents(id: string, query: ExamStudentQuery = {}): Promise<PageResult<ExamStudentRow>> {
  return request<PageResult<ExamStudentRow>>({ url: `/exams/${id}/students`, method: 'get', params: query })
}

/** POST /api/exams/{id}/seating 自动排座（按学号升序） */
export function autoSeatExam(id: string, strategy = 'STUDENT_NO'): Promise<SeatingResult> {
  return request<SeatingResult>({ url: `/exams/${id}/seating`, method: 'post', data: { strategy } })
}

/** POST /api/exams/conflicts 考试冲突检测 */
export function detectExamConflicts(payload: ExamConflictQuery): Promise<ExamConflictResult> {
  return request<ExamConflictResult>({ url: '/exams/conflicts', method: 'post', data: payload })
}

/** GET /api/exams/my 我的考试（学生） */
export function fetchMyExams(): Promise<MyExamRow[]> {
  return request<MyExamRow[]>({ url: '/exams/my', method: 'get' })
}

/** GET /api/exams/my-invigilation 我的监考（教师） */
export function fetchMyInvigilation(): Promise<MyInvigilationRow[]> {
  return request<MyInvigilationRow[]>({ url: '/exams/my-invigilation', method: 'get' })
}

/** GET /api/exams/statistics 考试统计 */
export function fetchExamStatistics(termId?: string): Promise<ExamStatistics> {
  return request<ExamStatistics>({ url: '/exams/statistics', method: 'get', params: { termId } })
}

/** GET /api/exams/options/classes 教学班下拉 */
export function fetchExamClassOptions(): Promise<ExamClassOption[]> {
  return request<ExamClassOption[]>({ url: '/exams/options/classes', method: 'get' })
}

/** GET /api/exams/options/classrooms 教室下拉 */
export function fetchExamClassroomOptions(): Promise<ExamClassroomOption[]> {
  return request<ExamClassroomOption[]>({ url: '/exams/options/classrooms', method: 'get' })
}

/** GET /api/exams/options/teachers 教师下拉 */
export function fetchExamTeacherOptions(): Promise<ExamTeacherOption[]> {
  return request<ExamTeacherOption[]>({ url: '/exams/options/teachers', method: 'get' })
}

/** GET /api/exams/export 导出考试安排 CSV */
export function exportExams(termId?: string): Promise<Blob> {
  return fetchBlob('/exams/export', { termId })
}

/* ============================ 补缓考 ============================ */

/** GET /api/exams/specials/eligible 学生可报的补考课程 / 缓考考试 */
export function fetchSpecialEligible(
  applyType: SpecialApplyType
): Promise<Array<SpecialEligibleMakeup | SpecialEligibleDelay>> {
  return request<Array<SpecialEligibleMakeup | SpecialEligibleDelay>>({
    url: '/exams/specials/eligible',
    method: 'get',
    params: { applyType }
  })
}

/** GET /api/exams/specials 补缓考申请分页 */
export function fetchSpecialApplies(query: SpecialApplyQuery = {}): Promise<PageResult<SpecialApplyRow>> {
  return request<PageResult<SpecialApplyRow>>({ url: '/exams/specials', method: 'get', params: query })
}

/** GET /api/exams/specials/{id} 补缓考申请详情 */
export function fetchSpecialApplyDetail(id: string): Promise<SpecialApplyDetail> {
  return request<unknown>({ url: `/exams/specials/${id}`, method: 'get' }).then((raw) => {
    const row = camelizeRow(raw)
    return {
      ...(row as unknown as SpecialApplyDetail),
      reason: String(row.reason ?? ''),
      auditComment: String(row.auditComment ?? '')
    }
  })
}

/** POST /api/exams/specials 提交补缓考申请（学生） */
export function createSpecialApply(payload: SpecialApplyInput): Promise<string> {
  return request<string>({ url: '/exams/specials', method: 'post', data: payload })
}

/** POST /api/exams/specials/{id}/withdraw 撤回补缓考申请（学生） */
export function withdrawSpecialApply(id: string): Promise<void> {
  return request<void>({ url: `/exams/specials/${id}/withdraw`, method: 'post' })
}

/** POST /api/exams/specials/{id}/audit 审核单条补缓考申请 */
export function auditSpecialApply(id: string, payload: SpecialAuditInput): Promise<void> {
  return request<void>({ url: `/exams/specials/${id}/audit`, method: 'post', data: payload })
}

/** POST /api/exams/specials/batch-audit 批量审核补缓考申请 */
export function batchAuditSpecialApplies(ids: string[], decision: 'APPROVE' | 'REJECT', comment: string): Promise<void> {
  return request<void>({
    url: '/exams/specials/batch-audit',
    method: 'post',
    data: { ids, decision, comment }
  })
}

/** GET /api/exams/specials/statistics 补缓考统计 */
export function fetchSpecialStatistics(termId?: string): Promise<SpecialStatistics> {
  return request<SpecialStatistics>({ url: '/exams/specials/statistics', method: 'get', params: { termId } })
}

/* ============================ 统考成绩 ============================ */

/** GET /api/exams/unified-scores 统考成绩分页 */
export function fetchUnifiedScores(query: UnifiedScoreQuery = {}): Promise<PageResult<UnifiedScoreRow>> {
  return request<PageResult<UnifiedScoreRow>>({ url: '/exams/unified-scores', method: 'get', params: query })
}

/** GET /api/exams/unified-scores/{id} 统考成绩详情 */
export function fetchUnifiedScoreDetail(id: string): Promise<UnifiedScoreDetail> {
  return request<unknown>({ url: `/exams/unified-scores/${id}`, method: 'get' }).then((raw) => {
    return camelizeRow(raw) as unknown as UnifiedScoreDetail
  })
}

/** POST /api/exams/unified-scores 新增统考成绩 */
export function createUnifiedScore(payload: UnifiedScoreSaveInput): Promise<string> {
  return request<string>({ url: '/exams/unified-scores', method: 'post', data: payload })
}

/** PUT /api/exams/unified-scores/{id} 编辑统考成绩 */
export function updateUnifiedScore(id: string, payload: UnifiedScoreSaveInput): Promise<void> {
  return request<void>({ url: `/exams/unified-scores/${id}`, method: 'put', data: payload })
}

/** DELETE /api/exams/unified-scores/{id} 删除统考成绩 */
export function deleteUnifiedScore(id: string): Promise<void> {
  return request<void>({ url: `/exams/unified-scores/${id}`, method: 'delete' })
}

/** POST /api/exams/unified-scores/import CSV 批量导入统考成绩 */
export function importUnifiedScores(file: File): Promise<UnifiedImportResult> {
  const form = new FormData()
  form.append('file', file)
  return request<UnifiedImportResult>({
    url: '/exams/unified-scores/import',
    method: 'post',
    data: form,
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/** GET /api/exams/unified-scores/export 导出统考成绩 CSV */
export function exportUnifiedScores(examType?: string): Promise<Blob> {
  return fetchBlob('/exams/unified-scores/export', { examType })
}

/** GET /api/exams/unified-scores/my 我的统考成绩（学生） */
export function fetchMyUnifiedScores(): Promise<MyUnifiedScoreRow[]> {
  return request<MyUnifiedScoreRow[]>({ url: '/exams/unified-scores/my', method: 'get' })
}