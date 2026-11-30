/**
 * 模块 1 前端类型定义。
 * 后端 BigDecimal 统一序列化为字符串，避免 JavaScript 浮点精度问题；
 * 因此学分、绩点、金额字段这里都用 string 接收。
 */
export interface ApiResult<T> {
  code: number
  message: string
  data: T
  traceId?: string
  timestamp?: string
}

export interface LoginResult {
  userId: number
  username: string
  realName: string
  userType:
    | 'STUDENT'
    | 'TEACHER'
    | 'ADMIN'
    | 'ACADEMIC'
    | 'SECRETARY'
    | 'SUPER_ADMIN'
    | 'ACADEMIC_ADMIN'
    | 'DEPT_SECRETARY'
  roles: string[]
  token: string | null
  expireSeconds: number | null
}

export interface StudentProfile {
  studentNo: string
  deptId: number
  deptName: string
  majorId: number
  majorName: string
  directionId: number | null
  directionName: string | null
  classId: number
  className: string
  gradeYear: number
  studyForm: string
  enrollmentDate: string
  expectedGraduationDate: string
  maxStudyEndDate: string
  studyStatus: string
  politicalStatus: string | null
  nationality: string | null
  nativePlace: string | null
  idCardMasked: string | null
  phone: string | null
  email: string | null
  address: string | null
  guardianName: string | null
  guardianPhone: string | null
  bankName: string | null
  bankAccountMasked: string | null
}

export interface TeacherProfile {
  teacherNo: string
  deptId: number
  deptName: string
  teacherName: string
  title: string | null
  degree: string | null
  teacherType: string | null
  hireDate: string | null
  phone: string | null
  email: string | null
}

export interface Profile {
  userType: string
  userId: number
  username: string
  realName: string
  avatar: string | null
  gender: number | null
  student: StudentProfile | null
  teacher: TeacherProfile | null
}

export interface ProgramCourse {
  programCourseId: number
  courseId: number
  courseCode: string
  courseName: string
  categoryId: number
  categoryName: string
  credit: string
  totalHours: number
  assessType: string
  courseAttr: string
  sortNo: number
  studyStatus: 'PASSED' | 'FAILED' | 'STUDYING' | 'NOT_STARTED'
}

export interface ProgramTerm {
  termNo: number
  termName: string
  requiredCredits: string
  courses: ProgramCourse[]
}

export interface ProgramSummary {
  courseCount: number
  totalCredits: string
  passedCourseCount: number
  passedCredits: string
}

export interface Program {
  programId: number
  programCode: string
  programName: string
  versionNo: number
  majorName: string
  directionName: string | null
  gradeYear: number
  durationYears: string
  totalCredits: string
  currentTermId: number
  currentTermNo: number
  terms: ProgramTerm[]
  summary: ProgramSummary
}

export interface CategoryRequirement {
  categoryId: number
  parentId: number
  categoryCode: string
  categoryName: string
  categoryType: string
  level: number
  requiredCredits: string
  electiveCredits: string
  isPublicElective: boolean
}

export interface Requirement {
  programId: number
  programName: string
  totalRequiredCredits: string
  categorySumCredits: string
  consistent: boolean
  categories: CategoryRequirement[]
  publicElective: {
    configured: boolean
    requiredCredits: string
  }
}

export interface LedgerSummary {
  requiredCredits: string
  earnedCredits: string
  studyingCredits: string
  recognizedCredits: string
  gapCredits: string
  projectedGapCredits: string
  completionRate: string
}

export interface LedgerCategory extends LedgerSummary {
  categoryId: number
  categoryCode: string
  categoryName: string
  categoryType: string
}

export interface CreditLedger {
  studentId: number
  programId: number
  programName: string
  graduationRequiredCredits: string
  lastCalcTime: string
  summary: LedgerSummary
  categories: LedgerCategory[]
}

export interface CreditSummary {
  totalRequired: string
  totalEarned: string
  totalStudying: string
  totalRecognized: string
  totalCompleted: string
  totalGap: string
  projectedGap: string
  completionRate: string
  graduationRequired: string
  graduationGap: string
  expectedGraduationDate: string
  maxStudyEndDate: string
  studyStatus: string
}

export interface ElectiveDetail {
  courseId: number
  courseCode: string
  courseName: string
  categoryName: string
  credit: string
  scoreMode: string
  totalScore: string | null
  levelResult: string | null
  isPass: boolean | null
  termId: number | null
  termName: string | null
  sourceType: 'GRADE' | 'STUDYING' | 'SUBSTITUTION' | 'RECOGNITION'
}

export interface PublicElective {
  programId: number
  configured: boolean
  requiredCredits: string
  earnedCredits: string
  studyingCredits: string
  recognizedCredits: string
  substitutionCredits: string
  substitutionCap: string
  gapCredits: string
  details: ElectiveDetail[]
}

export interface WarningInfo {
  hasWarning: boolean
  warnType: string | null
  level: string | null
  termId: number | null
  academicYear: string | null
  gpa: string | null
  failedCredits: string | null
  totalCredits: string | null
  ratio: string | null
  status: string | null
  thresholdSnapshot: string | null
}

export interface TermGpa {
  termId: number
  termName: string
  academicYear: string
  gpa: string
  totalCredits: string
  calcTime: string
}

export interface StudyProgress {
  studentId: number
  studyStatus: string
  currentTermId: number
  currentTermName: string
  termGpa: string
  termCredits: string
  termGradePoints: string
  cumulativeGpa: string
  cumulativeCredits: string
  cumulativeGradePoints: string
  warning: WarningInfo | null
  termHistory: TermGpa[]
}

export interface ScheduleItem {
  dayOfWeek: number
  sectionStart: number
  sectionEnd: number
  weekStart: number
  weekEnd: number
  weekPattern: string
  classroomName: string | null
  buildingName: string | null
}

export interface TeachingClass {
  classId: number
  classCode: string
  className: string
  courseId: number
  courseCode: string
  courseName: string
  termId: number
  termName: string
  classType: string
  credit: string
  totalHours: number
  capacity: number
  selectedCount: number
  teacherRole: string
  schedules: ScheduleItem[]
}

export interface TeacherHome {
  teacher: TeacherProfile
  currentTermId: number
  currentTermName: string
  teachingClasses: TeachingClass[]
  totalClasses: number
  totalStudents: number
  totalHours: number
}

export interface ContactForm {
  phone?: string
  email?: string
  address?: string
}