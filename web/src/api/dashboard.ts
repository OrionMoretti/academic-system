import { request } from './http'

export interface DashboardStat {
  totalStudents: string | number
  totalTeachers: string | number
  totalCourses: string | number
  totalClasses: string | number
  pendingApplications: string | number
  activeWarnings: string | number
}

export interface DashboardHeat {
  classId: string
  classCode?: string
  className?: string
  courseName?: string
  capacity: string | number
  selectedCount: string | number
  rate: string | number
}

export interface DashboardBucket {
  label: string
  count: string | number
  ratio: string | number
}

export interface DashboardTrend {
  termName: string
  count: string | number
}

export interface DashboardWarningItem {
  id: string
  studentNo?: string
  studentName?: string
  warnType?: string
  level?: string
  status?: string
  academicYear?: string
  termName?: string
  gpa?: string | number | null
  failedCredits?: string | number | null
  ratio?: string | number | null
  createTime?: string
}

export interface DashboardWarningSummary {
  total: string | number
  byLevel: DashboardBucket[]
  byType: DashboardBucket[]
  recent: DashboardWarningItem[]
}

export interface DashboardPassRate {
  total: string | number
  passed: string | number
  rate: string | number
}

export interface DashboardCreditCategory {
  categoryId: string
  categoryName: string
  earnedCredits: string | number
  requiredCredits?: string | number
}

export interface DashboardPortalOverview {
  userType: 'STUDENT' | 'TEACHER'
  gpa?: string | number | null
  earnedCredits: string | number
  studyingCredits: string | number
  recognizedCredits: string | number
  gapCredits: string | number
  activeWarnings: string | number
  classCount: string | number
  studentCount: string | number
  totalHours: string | number
  currentTermName?: string
}

export interface DashboardGpaPoint {
  termName: string
  gpa: string | number | null
}

export const dashboardApi = {
  stats: () => request<DashboardStat>({ url: '/dashboard/stats' }),
  selectionHeat: (limit = 8) =>
    request<DashboardHeat[]>({ url: '/dashboard/selection-heat', params: { limit } }),
  gradeDistribution: () => request<DashboardBucket[]>({ url: '/dashboard/grade-distribution' }),
  gpaDistribution: () => request<DashboardBucket[]>({ url: '/dashboard/gpa-distribution' }),
  retakeTrend: () => request<DashboardTrend[]>({ url: '/dashboard/retake-trend' }),
  warnings: () => request<DashboardWarningSummary>({ url: '/dashboard/warnings' }),
  passRate: () => request<DashboardPassRate>({ url: '/dashboard/pass-rate' }),
  creditStructure: () => request<DashboardCreditCategory[]>({ url: '/dashboard/credit-structure' })
}

export const portalDashboardApi = {
  overview: () => request<DashboardPortalOverview>({ url: '/portal/dashboard/overview' }),
  gpaTrend: () => request<DashboardGpaPoint[]>({ url: '/portal/dashboard/gpa-trend' }),
  gradeDistribution: () => request<DashboardBucket[]>({ url: '/portal/dashboard/grade-distribution' }),
  credits: () => request<DashboardCreditCategory[]>({ url: '/portal/dashboard/credits' }),
  warnings: () => request<DashboardWarningSummary>({ url: '/portal/dashboard/warnings' })
}