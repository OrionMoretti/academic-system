import { request } from './http'

/** 分页结果（后端 Long 统一字符串化）。 */
export interface PageResult<T> {
  records: T[]
  total: string | number
  pageNum: string | number
  pageSize: string | number
}

export interface WarningBatch {
  id: string
  batchNo: string
  termId: string
  termCode?: string
  academicYear?: string
  batchType: string
  startTime?: string
  endTime?: string
  status: string
  totalStudents?: number
  warningCount?: number
  operatorId?: string
  ruleSnapshot?: string
  remark?: string
  createTime?: string
  recordCount?: string | number
}

export interface WarningRecord {
  id: string
  batchId: string
  batchNo: string
  studentId: string
  studentNo: string
  studentName: string
  gradeYear?: number
  majorName?: string
  className?: string
  warnType: string
  level: string
  termId: string
  termCode?: string
  academicYear?: string
  gpa?: string
  failedCredits?: string
  totalCredits?: string
  ratio?: string
  status: string
  handleRemark?: string
  createTime?: string
}

export interface WarningSummary {
  total: string | number
  active: string | number
  handled: string | number
  closed: string | number
  scoreWarning: string | number
  academicCrisis: string | number
  byTerm: { termId: string | number; total: string | number }[]
}

export interface WarningDetail extends WarningRecord {
  handles: Record<string, any>[]
  notices: Record<string, any>[]
}

export interface WarningRunPayload {
  termId: string
  batchType: 'SEMESTER' | 'YEAR' | 'TWO_YEAR'
  remark?: string
}

export function listWarningBatches(params: Record<string, unknown>) {
  return request<PageResult<WarningBatch>>({ url: '/warnings/batches', method: 'get', params })
}

export function runWarningBatch(data: WarningRunPayload) {
  return request<WarningBatch>({ url: '/warnings/batches/run', method: 'post', data })
}

export function getWarningBatch(id: string) {
  return request<Record<string, any>>({ url: `/warnings/batches/${id}`, method: 'get' })
}

export function listWarningRecords(params: Record<string, unknown>) {
  return request<PageResult<WarningRecord>>({ url: '/warnings/records', method: 'get', params })
}

export function getWarningRecord(id: string) {
  return request<WarningDetail>({ url: `/warnings/records/${id}`, method: 'get' })
}

export function getMyWarnings(params: Record<string, unknown>) {
  return request<PageResult<WarningRecord>>({ url: '/warnings/my', method: 'get', params })
}

export function addWarningHandle(id: string, data: Record<string, unknown>) {
  return request<Record<string, any>>({ url: `/warnings/records/${id}/handles`, method: 'post', data })
}

export function updateWarningStatus(id: string, data: Record<string, unknown>) {
  return request<Record<string, any>>({ url: `/warnings/records/${id}/status`, method: 'put', data })
}

export function addWarningNotice(id: string, data: Record<string, unknown>) {
  return request<Record<string, any>>({ url: `/warnings/records/${id}/notices`, method: 'post', data })
}

export function listWarningNotices(id: string) {
  return request<Record<string, any>[]>({ url: `/warnings/records/${id}/notices`, method: 'get' })
}

export function getWarningSummary(termId?: string) {
  return request<WarningSummary>({ url: '/warnings/summary', method: 'get', params: { termId } })
}