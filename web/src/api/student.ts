import { request } from './http'

/** 统一分页返回（后端 Long 统一转字符串）。 */
export interface PageResult<T> {
  records: T[]
  total: string | number
  pageNum: string | number
  pageSize: string | number
}

export interface StudentRow {
  id: string
  studentNo: string
  studentName: string
  gender?: number
  studyStatus: string
  gradeYear?: number
  enrollmentDate?: string
  expectedGraduationDate?: string
  maxStudyEndDate?: string
  phone?: string
  email?: string
  majorName?: string
  deptName?: string
  className?: string
}

export interface StudentDetail {
  student: Record<string, any>
  registrations: Record<string, any>[]
  statusChanges: Record<string, any>[]
  majorHistories: Record<string, any>[]
  recognitions: Record<string, any>[]
  disciplines: Record<string, any>[]
  certificates: Record<string, any>[]
}

export interface StudentQuery {
  keyword?: string
  deptId?: string
  majorId?: string
  classId?: string
  gradeYear?: number
  studyStatus?: string
  pageNum?: number
  pageSize?: number
}

export function listStudents(params: StudentQuery) {
  return request<PageResult<StudentRow>>({ url: '/students', method: 'get', params })
}

export function getStudent360(id: string) {
  return request<StudentDetail>({ url: `/students/${id}/360`, method: 'get' })
}

export function updateStudent(id: string, data: Record<string, unknown>) {
  return request<void>({ url: `/students/${id}`, method: 'put', data })
}

export function getMyStudentInfo() {
  return request<StudentDetail>({ url: '/students/me', method: 'get' })
}

export function listRegistrations(params: Record<string, unknown>) {
  return request<PageResult<Record<string, any>>>({ url: '/students/registrations', method: 'get', params })
}

export function registerStudent(data: { studentId: string; termId: string; remark?: string }) {
  return request<Record<string, any>>({ url: '/students/registrations', method: 'post', data })
}

export function batchRegister(data: { termId: string; studentIds: string[] }) {
  return request<Record<string, any>>({ url: '/students/registrations/batch', method: 'post', data })
}

export function listStatusChanges(params: Record<string, unknown>) {
  return request<PageResult<Record<string, any>>>({ url: '/students/status-changes', method: 'get', params })
}

export function getStatusChange(id: string) {
  return request<Record<string, any>>({ url: `/students/status-changes/${id}`, method: 'get' })
}

export function submitStatusChange(data: Record<string, unknown>) {
  return request<Record<string, any>>({ url: '/students/status-changes', method: 'post', data })
}

export function withdrawStatusChange(id: string) {
  return request<void>({ url: `/students/status-changes/${id}/withdraw`, method: 'post' })
}

export function deptAuditStatusChange(id: string, data: { opinion?: string }) {
  return request<void>({ url: `/students/status-changes/${id}/dept-audit`, method: 'post', data })
}

export function academicAuditStatusChange(id: string, data: { opinion?: string }, pass = true) {
  return request<void>({ url: `/students/status-changes/${id}/academic-audit`, method: 'post', data, params: { pass } })
}

export function listMajorHistories(params: Record<string, unknown>) {
  return request<PageResult<Record<string, any>>>({ url: '/students/major-histories', method: 'get', params })
}

export function listRecognitions(params: Record<string, unknown>) {
  return request<PageResult<Record<string, any>>>({ url: '/students/credit-recognitions', method: 'get', params })
}

export function submitRecognition(data: Record<string, unknown>) {
  return request<Record<string, any>>({ url: '/students/credit-recognitions', method: 'post', data })
}

export function auditRecognition(id: string, data: { pass: boolean; opinion?: string }) {
  return request<void>({ url: `/students/credit-recognitions/${id}/audit`, method: 'post', data })
}

export function listDisciplines(params: Record<string, unknown>) {
  return request<PageResult<Record<string, any>>>({ url: '/students/disciplines', method: 'get', params })
}

export function addDiscipline(data: Record<string, unknown>) {
  return request<Record<string, any>>({ url: '/students/disciplines', method: 'post', data })
}

export function removeDiscipline(id: string) {
  return request<void>({ url: `/students/disciplines/${id}`, method: 'delete' })
}

export function recalculateStudyDuration() {
  return request<Record<string, any>>({ url: '/students/study-duration/recalculate', method: 'post' })
}

export function listGraduationAudits(params: Record<string, unknown>) {
  return request<PageResult<Record<string, any>>>({ url: '/students/graduation-audits', method: 'get', params })
}

export function runGraduationAudit(data: Record<string, unknown>) {
  return request<Record<string, any>>({ url: '/students/graduation-audits/run', method: 'post', data })
}

export function getGraduationAudit(id: string) {
  return request<Record<string, any>>({ url: `/students/graduation-audits/${id}`, method: 'get' })
}

export function listCertificates(params: Record<string, unknown>) {
  const { certificateType, ...rest } = params
  return request<PageResult<Record<string, any>>>({
    url: '/students/certificates',
    method: 'get',
    params: { ...rest, type: certificateType || rest.type }
  })
}

export function issueCertificate(data: { studentId: string; certificateType: string; remark?: string }) {
  return request<Record<string, any>>({ url: '/students/certificates', method: 'post', data })
}

export function replaceCertificate(id: string, data: { reason?: string }) {
  return request<Record<string, any>>({ url: `/students/certificates/${id}/replace`, method: 'post', data: { ...data, oldCertificateId: id } })
}

export function revokeCertificate(id: string) {
  return request<void>({ url: `/students/certificates/${id}/revoke`, method: 'post' })
}