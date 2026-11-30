import { request } from './http'
import type {
  ContactForm,
  CreditLedger,
  CreditSummary,
  Profile,
  Program,
  PublicElective,
  Requirement,
  StudyProgress,
  TeacherHome
} from './types'

/** GET /api/portal/profile */
export function fetchProfile(): Promise<Profile> {
  return request<Profile>({ url: '/portal/profile', method: 'get' })
}

/** PUT /api/portal/profile/contact */
export function updateContact(data: ContactForm): Promise<void> {
  return request<void>({ url: '/portal/profile/contact', method: 'put', data })
}

/** GET /api/portal/program?termNo= */
export function fetchProgram(termNo?: number): Promise<Program> {
  return request<Program>({
    url: '/portal/program',
    method: 'get',
    params: termNo ? { termNo } : undefined
  })
}

/** GET /api/portal/program/requirements */
export function fetchRequirements(): Promise<Requirement> {
  return request<Requirement>({ url: '/portal/program/requirements', method: 'get' })
}

/** GET /api/portal/credit-ledger */
export function fetchCreditLedger(): Promise<CreditLedger> {
  return request<CreditLedger>({ url: '/portal/credit-ledger', method: 'get' })
}

/** GET /api/portal/credit-ledger/summary */
export function fetchCreditSummary(): Promise<CreditSummary> {
  return request<CreditSummary>({ url: '/portal/credit-ledger/summary', method: 'get' })
}

/** GET /api/portal/public-elective-requirement */
export function fetchPublicElective(): Promise<PublicElective> {
  return request<PublicElective>({ url: '/portal/public-elective-requirement', method: 'get' })
}

/** GET /api/portal/study-progress */
export function fetchStudyProgress(): Promise<StudyProgress> {
  return request<StudyProgress>({ url: '/portal/study-progress', method: 'get' })
}

/** GET /api/portal/teacher-profile */
export function fetchTeacherHome(): Promise<TeacherHome> {
  return request<TeacherHome>({ url: '/portal/teacher-profile', method: 'get' })
}