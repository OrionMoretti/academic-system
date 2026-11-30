/**
 * 模块 5「成绩与评教」接口封装。
 *
 * 约定：
 * - 后端统一返回 Result<T>，http.ts 已解包 Result.data；
 * - ID / BigDecimal 在响应中均为字符串，前端按 string 接收，提交时数字字段转 number；
 * - 分页对象与 base.ts 的 PageResult 一致（total 等为字符串）；
 * - 文件流（CSV / PDF）使用独立的 fetch，避免 axios 响应拦截器把 Blob 当成业务包。
 */
import { request, TOKEN_KEY } from './http'
import type { PageResult } from './base'

export type { PageResult }

// ---------------------------------------------------------------------------
// 公共查询参数
// ---------------------------------------------------------------------------

export interface GradeQuery {
  termId?: string | number
  classId?: string | number
  courseId?: string | number
  status?: string
  pageNum?: number
  pageSize?: number
}

export interface ChangeQuery {
  status?: string
  classId?: string | number
  pageNum?: number
  pageSize?: number
}

export interface EvalTaskQuery {
  status?: string
  termId?: string | number
  pageNum?: number
  pageSize?: number
}

// ---------------------------------------------------------------------------
// 成绩录入：学期 / 教学班 / 名单 / 考核方案 / 分项
// ---------------------------------------------------------------------------

export interface GradeTermOption {
  id: string
  termCode: string
  academicYear: string
  termNo: number | string
}

export interface GradeClassRow {
  classId: string
  classCode: string
  className: string
  courseId: string
  courseCode: string
  courseName: string
  scoreMode: string
  assessType: string
  credit: string
  selectedCount: number | string
  termId: string
  termName: string
  status: string
  batchStatus: string | null
}

export interface GradeCourseOption {
  id: string
  courseCode: string
  courseName: string
}

export interface GradeOptions {
  terms: GradeTermOption[]
  classes: GradeClassRow[]
  courses: GradeCourseOption[]
}

export interface GradeStudentRow {
  studentId: string
  studentNo: string
  studentName: string
  gradeId: string | null
  usualScore: string | null
  midtermScore: string | null
  experimentScore: string | null
  finalScore: string | null
  totalScore: string | null
  gradePoint: string | null
  levelResult: string | null
  isPass: boolean | number | null
  status: string | null
  examStatus: string | null
  midtermAbsent: number | null
  recordType: string | null
  attemptNo: number | null
  version: number | null
}

export interface GradeRoster {
  classId: string
  className: string
  courseName: string
  scoreMode: string
  assessType: string
  students: GradeStudentRow[]
}

export interface GradeComponentScoreRow {
  studentId: string
  studentNo: string
  studentName: string
  componentType: string
  score: string | null
  remark: string | null
}

export interface AssessComponent {
  id?: string
  componentType: string
  componentName: string
  weight: string
  fullScore: string
  sortNo: number | string
  status?: number | string
}

export interface AssessConfig {
  classId: string
  className: string
  courseName: string
  scoreMode: string
  configured: boolean
  components: AssessComponent[]
}

export interface CalculateRow extends GradeStudentRow {
  error?: string | null
}

export interface CalculateResult {
  classId: string
  scoreMode: string
  configs: AssessComponent[]
  students: CalculateRow[]
}

export interface GradeComponentSaveItem {
  studentId: string | number
  score: number | null
}

export function fetchGradeOptions(termId?: string | number): Promise<GradeOptions> {
  return request<GradeOptions>({ url: '/grades/options', method: 'get', params: { termId } })
}

export function fetchGradeClasses(termId?: string | number): Promise<GradeClassRow[]> {
  return request<GradeClassRow[]>({ url: '/grades/classes', method: 'get', params: { termId } })
}

export function fetchGradeStudents(classId: string | number): Promise<GradeRoster> {
  return request<GradeRoster>({ url: `/grades/classes/${classId}/students`, method: 'get' })
}

export function fetchGradeComponentScores(classId: string | number): Promise<GradeComponentScoreRow[]> {
  return request<GradeComponentScoreRow[]>({
    url: `/grades/classes/${classId}/components`,
    method: 'get'
  })
}

export function fetchAssessConfig(classId: string | number): Promise<AssessConfig> {
  return request<AssessConfig>({ url: '/grades/assess-config', method: 'get', params: { classId } })
}

export function saveAssessConfig(
  classId: string | number,
  components: AssessComponent[]
): Promise<void> {
  return request<void>({
    url: '/grades/assess-config',
    method: 'put',
    data: {
      classId: Number(classId),
      components: components.map((item) => ({
        componentType: item.componentType,
        componentName: item.componentName,
        weight: Number(item.weight),
        fullScore: Number(item.fullScore),
        sortNo: Number(item.sortNo)
      }))
    }
  })
}

export function saveGradeComponentScores(
  classId: string | number,
  componentType: string,
  items: GradeComponentSaveItem[]
): Promise<number> {
  return request<number>({
    url: `/grades/classes/${classId}/components`,
    method: 'post',
    data: {
      classId: Number(classId),
      componentType,
      items: items.map((item) => ({
        studentId: Number(item.studentId),
        score: item.score === null || item.score === undefined ? null : Number(item.score)
      }))
    }
  })
}

export function calculateGrades(classId: string | number): Promise<CalculateResult> {
  return request<CalculateResult>({
    url: `/grades/classes/${classId}/calculate`,
    method: 'post'
  })
}

export function submitClassGrades(classId: string | number): Promise<string> {
  return request<string>({ url: `/grades/classes/${classId}/submit`, method: 'post' })
}

// ---------------------------------------------------------------------------
// 成绩台账 / 明细 / 修改
// ---------------------------------------------------------------------------

export interface GradeRecordRow {
  id: string
  studentId: string
  studentNo: string
  studentName: string
  classId: string
  /** 后端成绩台账里该字段为教学班编码（tc.class_code），不是班级名称 */
  className: string
  courseCode: string
  courseName: string
  termId: string
  termName: string
  totalScore: string | null
  gradePoint: string | null
  levelResult: string | null
  isPass: boolean | number | null
  scoreMode: string
  recordType: string
  attemptNo: number
  status: string
  examStatus: string
  isEffective: boolean | number | null
  archiveScore: string | null
  archiveRemark: string | null
  version: number | null
}

export interface GradeRecordLog {
  id: string
  action: string
  beforeJson: string | null
  afterJson: string | null
  operatorId: string | null
  operateTime: string
  remark: string | null
}

/** 成绩明细：后端返回 g.*（数据库 snake_case 列）并附加驼峰关联字段。 */
export interface GradeRecordDetail {
  id: string
  studentNo: string
  studentName: string
  courseCode: string
  courseName: string
  className: string
  termName: string
  total_score?: string | null
  grade_point?: string | null
  level_result?: string | null
  archive_score?: string | null
  archive_remark?: string | null
  exam_status?: string | null
  midterm_absent?: number | null
  record_type?: string | null
  attempt_no?: number | null
  is_pass?: boolean | number | null
  status?: string | null
  score_mode?: string | null
  remark?: string | null
  logs: GradeRecordLog[]
  [key: string]: unknown
}

export interface GradeRecordUpdateInput {
  levelResult?: string | null
  examStatus?: string | null
  midtermAbsent?: number | null
  remark?: string | null
}

export interface ExamStatusInput {
  examStatus: string
  midtermAbsent: number
  reason?: string
}

export function fetchGradeRecords(query: GradeQuery = {}): Promise<PageResult<GradeRecordRow>> {
  return request<PageResult<GradeRecordRow>>({ url: '/grades/grade-records', method: 'get', params: query })
}

export function fetchGradeRecordDetail(id: string | number): Promise<GradeRecordDetail> {
  return request<GradeRecordDetail>({ url: `/grades/grade-records/${id}`, method: 'get' })
}

export function updateGradeRecord(
  id: string | number,
  payload: GradeRecordUpdateInput
): Promise<void> {
  return request<void>({ url: `/grades/grade-records/${id}`, method: 'put', data: payload })
}

export function markExamStatus(id: string | number, payload: ExamStatusInput): Promise<void> {
  return request<void>({
    url: `/grades/grade-records/${id}/exam-status`,
    method: 'post',
    data: payload
  })
}

// ---------------------------------------------------------------------------
// 成绩统计 / 导出
// ---------------------------------------------------------------------------

export interface StatBucket {
  bucket: string
  count: number
}

export interface GradeStatistics {
  studentCount: number
  avgScore: string
  maxScore: string
  minScore: string
  passRate: string
  distribution: StatBucket[]
}

export interface GpaDistribution {
  studentCount: number
  avgGpa: string | null
  buckets: StatBucket[]
}

export function fetchGradeStatistics(params: {
  termId?: string | number
  classId?: string | number
  courseId?: string | number
}): Promise<GradeStatistics> {
  return request<GradeStatistics>({ url: '/grades/statistics', method: 'get', params })
}

export function fetchGpaDistribution(termId?: string | number): Promise<GpaDistribution> {
  return request<GpaDistribution>({ url: '/grades/gpa-distribution', method: 'get', params: { termId } })
}

export function exportGradesCsv(params: {
  termId?: string | number
  classId?: string | number
  courseId?: string | number
}): Promise<Blob> {
  return fetchBlob('/grades/export', params)
}

// ---------------------------------------------------------------------------
// 成绩审核（批次）
// ---------------------------------------------------------------------------

export interface GradeBatchRow {
  id: string
  batchNo: string
  classId: string
  classCode: string
  courseName: string
  teacherId: string
  teacherName: string
  termId: string
  termName: string
  studentCount: number
  status: string
  submitTime: string
  deptAuditBy: string | null
  deptAuditTime: string | null
  deptComment: string | null
  academicAuditBy: string | null
  academicAuditTime: string | null
  academicComment: string | null
}

export interface GradeBatchRecord {
  id: string
  studentNo: string
  studentName: string
  totalScore: string | null
  levelResult: string | null
  gradePoint: string | null
  isPass: boolean | number | null
  status: string
  remark: string | null
}

export interface GradeBatchDetail extends GradeBatchRow {
  records: GradeBatchRecord[]
}

interface RawBatchDetail {
  id: string
  batch_no?: string
  class_id?: string
  teacher_id?: string
  term_id?: string
  student_count?: number
  status?: string
  submit_time?: string
  dept_audit_by?: string | null
  dept_audit_time?: string | null
  dept_comment?: string | null
  academic_audit_by?: string | null
  academic_audit_time?: string | null
  academic_comment?: string | null
  classCode?: string
  courseName?: string
  termName?: string
  records?: GradeBatchRecord[]
}

function normalizeBatchDetail(raw: RawBatchDetail): GradeBatchDetail {
  return {
    id: String(raw.id),
    batchNo: String(raw.batch_no ?? ''),
    classId: String(raw.class_id ?? ''),
    classCode: raw.classCode ?? '',
    courseName: raw.courseName ?? '',
    teacherId: String(raw.teacher_id ?? ''),
    teacherName: '',
    termId: String(raw.term_id ?? ''),
    termName: raw.termName ?? '',
    studentCount: Number(raw.student_count ?? 0),
    status: raw.status ?? '',
    submitTime: raw.submit_time ?? '',
    deptAuditBy: raw.dept_audit_by ?? null,
    deptAuditTime: raw.dept_audit_time ?? null,
    deptComment: raw.dept_comment ?? null,
    academicAuditBy: raw.academic_audit_by ?? null,
    academicAuditTime: raw.academic_audit_time ?? null,
    academicComment: raw.academic_comment ?? null,
    records: raw.records ?? []
  }
}

export function fetchGradeBatches(query: GradeQuery = {}): Promise<PageResult<GradeBatchRow>> {
  return request<PageResult<GradeBatchRow>>({ url: '/grades/batches', method: 'get', params: query })
}

export async function fetchGradeBatchDetail(id: string | number): Promise<GradeBatchDetail> {
  const raw = await request<RawBatchDetail>({ url: `/grades/batches/${id}`, method: 'get' })
  return normalizeBatchDetail(raw)
}

export function deptAuditBatch(id: string | number, comment?: string): Promise<void> {
  return request<void>({
    url: `/grades/batches/${id}/dept-audit`,
    method: 'post',
    data: { comment: comment ?? null }
  })
}

export function academicAuditBatch(id: string | number, comment?: string): Promise<void> {
  return request<void>({
    url: `/grades/batches/${id}/academic-audit`,
    method: 'post',
    data: { comment: comment ?? null }
  })
}

export function rejectBatch(id: string | number, comment: string): Promise<void> {
  return request<void>({
    url: `/grades/batches/${id}/reject`,
    method: 'post',
    data: { comment }
  })
}

export function exportBatchCsv(id: string | number): Promise<Blob> {
  return fetchBlob(`/grades/batches/${id}/export`, {})
}

// ---------------------------------------------------------------------------
// 成绩修改申请
// ---------------------------------------------------------------------------

export interface ChangeApplyRow {
  id: string
  applyNo: string
  gradeId: string
  classId: string
  studentId: string
  studentNo: string
  studentName: string
  courseName: string
  classCode: string
  applicantName: string
  oldTotalScore: string | null
  newTotalScore: string | null
  newLevelResult: string | null
  oldGradePoint: string | null
  newGradePoint: string | null
  reason: string
  attachmentFileId: string | null
  status: string
  applicantId: string
  applyTime: string
  deptAuditBy: string | null
  deptAuditTime: string | null
  deptAuditComment: string | null
  academicAuditBy: string | null
  academicAuditTime: string | null
  academicAuditComment: string | null
  finishTime: string | null
}

export interface ChangeApplyDetail extends ChangeApplyRow {
  gradeLogs: GradeRecordLog[]
}

export interface ChangeApplyInput {
  gradeId: string | number
  newTotalScore?: number | string | null
  newLevelResult?: string | null
  reason: string
  attachmentFileId?: string | number | null
}

export interface ChangeAuditInput {
  decision: 'APPROVE' | 'REJECT'
  comment?: string | null
}

interface RawChangeApply {
  id: string
  apply_no?: string
  grade_id?: string
  class_id?: string
  student_id?: string
  studentNo?: string
  studentName?: string
  courseName?: string
  classCode?: string
  applicantName?: string
  old_total_score?: string | null
  new_total_score?: string | null
  new_level_result?: string | null
  old_grade_point?: string | null
  new_grade_point?: string | null
  reason?: string
  attachment_file_id?: string | null
  status?: string
  applicant_id?: string
  apply_time?: string
  dept_audit_by?: string | null
  dept_audit_time?: string | null
  dept_audit_comment?: string | null
  academic_audit_by?: string | null
  academic_audit_time?: string | null
  academic_audit_comment?: string | null
  finish_time?: string | null
  gradeLogs?: GradeRecordLog[]
}

function normalizeChangeApply(raw: RawChangeApply): ChangeApplyRow {
  return {
    id: String(raw.id),
    applyNo: raw.apply_no ?? '',
    gradeId: String(raw.grade_id ?? ''),
    classId: String(raw.class_id ?? ''),
    studentId: String(raw.student_id ?? ''),
    studentNo: raw.studentNo ?? '',
    studentName: raw.studentName ?? '',
    courseName: raw.courseName ?? '',
    classCode: raw.classCode ?? '',
    applicantName: raw.applicantName ?? '',
    oldTotalScore: raw.old_total_score ?? null,
    newTotalScore: raw.new_total_score ?? null,
    newLevelResult: raw.new_level_result ?? null,
    oldGradePoint: raw.old_grade_point ?? null,
    newGradePoint: raw.new_grade_point ?? null,
    reason: raw.reason ?? '',
    attachmentFileId: raw.attachment_file_id ?? null,
    status: raw.status ?? 'PENDING',
    applicantId: String(raw.applicant_id ?? ''),
    applyTime: raw.apply_time ?? '',
    deptAuditBy: raw.dept_audit_by ?? null,
    deptAuditTime: raw.dept_audit_time ?? null,
    deptAuditComment: raw.dept_audit_comment ?? null,
    academicAuditBy: raw.academic_audit_by ?? null,
    academicAuditTime: raw.academic_audit_time ?? null,
    academicAuditComment: raw.academic_audit_comment ?? null,
    finishTime: raw.finish_time ?? null
  }
}

export async function fetchChangeApplies(
  query: ChangeQuery = {}
): Promise<PageResult<ChangeApplyRow>> {
  const page = await request<PageResult<RawChangeApply>>({
    url: '/grades/change-applies',
    method: 'get',
    params: query
  })
  return { ...page, records: page.records.map(normalizeChangeApply) }
}

export async function fetchChangeApplyDetail(id: string | number): Promise<ChangeApplyDetail> {
  const raw = await request<RawChangeApply>({
    url: `/grades/change-applies/${id}`,
    method: 'get'
  })
  return { ...normalizeChangeApply(raw), gradeLogs: raw.gradeLogs ?? [] }
}

export function createChangeApply(payload: ChangeApplyInput): Promise<void> {
  return request<void>({
    url: '/grades/change-applies',
    method: 'post',
    data: {
      gradeId: Number(payload.gradeId),
      newTotalScore:
        payload.newTotalScore === null || payload.newTotalScore === undefined || payload.newTotalScore === ''
          ? null
          : Number(payload.newTotalScore),
      newLevelResult: payload.newLevelResult ?? null,
      reason: payload.reason,
      attachmentFileId:
        payload.attachmentFileId === null || payload.attachmentFileId === undefined || payload.attachmentFileId === ''
          ? null
          : Number(payload.attachmentFileId)
    }
  })
}

export function deptAuditChange(id: string | number, payload: ChangeAuditInput): Promise<void> {
  return request<void>({
    url: `/grades/change-applies/${id}/dept-audit`,
    method: 'post',
    data: payload
  })
}

export function academicAuditChange(id: string | number, payload: ChangeAuditInput): Promise<void> {
  return request<void>({
    url: `/grades/change-applies/${id}/academic-audit`,
    method: 'post',
    data: payload
  })
}

export function withdrawChangeApply(id: string | number): Promise<void> {
  return request<void>({ url: `/grades/change-applies/${id}/withdraw`, method: 'post' })
}

// ---------------------------------------------------------------------------
// 学生：我的成绩 / GPA / 成绩单 / 分项明细
// ---------------------------------------------------------------------------

export interface MyGradeRow {
  id: string
  termId: string
  termName: string
  courseCode: string
  courseName: string
  courseType: string
  credit: string
  totalScore: string | null
  archiveScore: string | null
  gradePoint: string | null
  levelResult: string | null
  scoreMode: string
  recordType: string
  attemptNo: number
  isPass: boolean | number | null
  examStatus: string
  midtermAbsent: number | null
  archiveRemark: string | null
  classCode: string
}

export interface GpaDetail {
  statType: string
  termId: string
  academicYear: string
  gpa: string | null
  credits: string
  gradePoints: string
  calcTime: string
}

export interface MyGpa {
  termGpa: string | null
  yearGpa: string | null
  cumulativeGpa: string | null
  details: GpaDetail[]
}

export interface TranscriptStudent {
  studentId: string
  studentNo: string
  studentName: string
  classId: string
  majorId: string
  gradeYear: string
  studyForm: string
  majorName: string
  className: string
  deptName: string
}

export interface TranscriptTerm {
  termId: string
  termName: string
  courses: MyGradeRow[]
}

export interface Transcript {
  student: TranscriptStudent
  terms: TranscriptTerm[]
  cumulativeGpa: string | null
  totalCredits: string | null
  totalGradePoints: string | null
}

interface RawTranscriptStudent {
  student_id?: string
  student_no?: string
  student_name?: string
  class_id?: string
  major_id?: string
  grade_year?: string
  study_form?: string
  major_name?: string
  class_name?: string
  dept_name?: string
}

interface RawTranscript {
  student: RawTranscriptStudent
  terms: TranscriptTerm[]
  cumulativeGpa?: string | null
  totalCredits?: string | null
  totalGradePoints?: string | null
}

export interface MyComponentRow {
  id: string
  classId: string
  classCode: string
  courseName: string
  termName: string
  componentType: string
  score: string | null
  remark: string | null
}

export function fetchMyGrades(params: {
  termId?: string | number
  courseType?: string
} = {}): Promise<MyGradeRow[]> {
  return request<MyGradeRow[]>({ url: '/grades/my', method: 'get', params })
}

export function fetchMyGpa(): Promise<MyGpa> {
  return request<MyGpa>({ url: '/grades/my-gpa', method: 'get' })
}

export async function fetchMyTranscript(): Promise<Transcript> {
  const raw = await request<RawTranscript>({ url: '/grades/my-transcript', method: 'get' })
  const s = raw.student ?? {}
  return {
    student: {
      studentId: String(s.student_id ?? ''),
      studentNo: s.student_no ?? '',
      studentName: s.student_name ?? '',
      classId: String(s.class_id ?? ''),
      majorId: String(s.major_id ?? ''),
      gradeYear: String(s.grade_year ?? ''),
      studyForm: s.study_form ?? '',
      majorName: s.major_name ?? '',
      className: s.class_name ?? '',
      deptName: s.dept_name ?? ''
    },
    terms: raw.terms ?? [],
    cumulativeGpa: raw.cumulativeGpa ?? null,
    totalCredits: raw.totalCredits ?? null,
    totalGradePoints: raw.totalGradePoints ?? null
  }
}

export function fetchMyComponents(): Promise<MyComponentRow[]> {
  return request<MyComponentRow[]>({ url: '/grades/my-components', method: 'get' })
}

export function downloadTranscriptPdf(): Promise<Blob> {
  return fetchBlob('/grades/transcript/pdf', {})
}

// ---------------------------------------------------------------------------
// 评教
// ---------------------------------------------------------------------------

export interface EvalTaskRow {
  id: string
  termId: string
  termName: string
  taskType: string
  title: string
  startTime: string
  endTime: string
  status: string
  anonymous: number
  description: string | null
  classCount: number
  recordCount: number
}

export interface EvalTaskSaveInput {
  termId: string | number
  taskType: string
  title: string
  startTime: string
  endTime: string
  anonymous: number
  description?: string | null
}

export interface EvalClassRow {
  id: string
  classId: string
  classCode: string
  courseName: string
  teacherId: string
  teacherName: string
  status: string
}

export interface EvalQuestionRow {
  id?: string
  questionNo: number | string
  questionText: string
  questionType: string
  maxScore: string
  sortNo: number | string
  required: number
}

export interface EvalQuestionInput {
  questionNo: number | string
  questionText: string
  questionType: string
  maxScore: string | number
  sortNo: number | string
  required: number
}

export interface EvalMyTaskRow {
  taskClassId: string
  taskId: string
  title: string
  taskType: string
  startTime: string
  endTime: string
  anonymous: number
  classCode: string
  courseName: string
  teacherName: string
  status: string
  submitted: number
}

export interface EvalTaskClassRaw {
  id: string
  task_id: string
  class_id: string
  teacher_id: string
  status: string
  classCode?: string
  courseName?: string
  teacherName?: string
}

export interface EvalTaskRaw {
  id: string
  term_id: string
  task_type: string
  title: string
  start_time: string
  end_time: string
  status: string
  anonymous: number
  description: string | null
}

export interface EvalRecordRow {
  id: string
  totalScore: string | null
  comment: string | null
  submitTime: string
  status: string
}

export interface EvalForm {
  taskClass: EvalTaskClassRaw
  task: EvalTaskRaw
  questions: EvalQuestionRow[]
  myRecord: EvalRecordRow | null
}

export interface EvalAnswerInput {
  questionId: string | number
  score?: number | null
  answerText?: string | null
}

export interface EvalSubmitInput {
  answers: EvalAnswerInput[]
  comment?: string | null
}

export interface EvalResultItem {
  taskClassId: string
  taskId: string
  classId: string
  classCode: string
  courseName: string
  teacherId: string
  teacherName: string
  recordCount: number
  avgScore: string
  studentCount: number
}

export interface EvalResults {
  task: EvalTaskRow | null
  items: EvalResultItem[]
}

export interface EvalAwardRow {
  teacherId: string
  teacherName: string
  recordCount: number
  avgScore: string
  rank: number
}

export function fetchEvalTasks(query: EvalTaskQuery = {}): Promise<PageResult<EvalTaskRow>> {
  return request<PageResult<EvalTaskRow>>({ url: '/eval/tasks', method: 'get', params: query })
}

export function createEvalTask(payload: EvalTaskSaveInput): Promise<void> {
  return request<void>({
    url: '/eval/tasks',
    method: 'post',
    data: { ...payload, termId: Number(payload.termId) }
  })
}

export function updateEvalTask(id: string | number, payload: EvalTaskSaveInput): Promise<void> {
  return request<void>({
    url: `/eval/tasks/${id}`,
    method: 'put',
    data: { ...payload, termId: Number(payload.termId) }
  })
}

export function deleteEvalTask(id: string | number): Promise<void> {
  return request<void>({ url: `/eval/tasks/${id}`, method: 'delete' })
}

export function publishEvalTask(id: string | number): Promise<void> {
  return request<void>({ url: `/eval/tasks/${id}/publish`, method: 'post' })
}

export function closeEvalTask(id: string | number): Promise<void> {
  return request<void>({ url: `/eval/tasks/${id}/close`, method: 'post' })
}

export function fetchEvalClasses(taskId: string | number): Promise<EvalClassRow[]> {
  return request<EvalClassRow[]>({ url: `/eval/tasks/${taskId}/classes`, method: 'get' })
}

export function saveEvalClasses(taskId: string | number, classIds: Array<string | number>): Promise<void> {
  return request<void>({
    url: `/eval/tasks/${taskId}/classes`,
    method: 'put',
    data: { classIds: classIds.map((id) => Number(id)) }
  })
}

export function fetchEvalQuestions(taskId: string | number): Promise<EvalQuestionRow[]> {
  return request<EvalQuestionRow[]>({ url: `/eval/tasks/${taskId}/questions`, method: 'get' })
}

export function saveEvalQuestions(
  taskId: string | number,
  questions: EvalQuestionInput[]
): Promise<void> {
  return request<void>({
    url: `/eval/tasks/${taskId}/questions`,
    method: 'put',
    data: {
      questions: questions.map((item, index) => ({
        questionNo: Number(item.questionNo) || index + 1,
        questionText: item.questionText,
        questionType: item.questionType,
        maxScore: Number(item.maxScore),
        sortNo: Number(item.sortNo) || index + 1,
        required: item.required
      }))
    }
  })
}

export function fetchMyEvalTasks(): Promise<EvalMyTaskRow[]> {
  return request<EvalMyTaskRow[]>({ url: '/eval/my-tasks', method: 'get' })
}

export function fetchEvalForm(taskClassId: string | number): Promise<EvalForm> {
  return request<EvalForm>({ url: `/eval/tasks/${taskClassId}/form`, method: 'get' })
}

export function submitEval(taskClassId: string | number, payload: EvalSubmitInput): Promise<void> {
  return request<void>({
    url: `/eval/tasks/${taskClassId}/submit`,
    method: 'post',
    data: payload
  })
}

export function fetchEvalResults(params: {
  taskId?: string | number
  classId?: string | number
} = {}): Promise<EvalResults> {
  return request<EvalResults>({ url: '/eval/results', method: 'get', params })
}

export function fetchEvalAwards(taskId: string | number): Promise<EvalAwardRow[]> {
  return request<EvalAwardRow[]>({ url: '/eval/teaching-award', method: 'get', params: { taskId } })
}

export function exportEvalCsv(taskId: string | number): Promise<Blob> {
  return fetchBlob('/eval/export', { taskId })
}

// ---------------------------------------------------------------------------
// 文件流
// ---------------------------------------------------------------------------

async function fetchBlob(path: string, params: Record<string, unknown> = {}): Promise<Blob> {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value))
    }
  }
  const query = search.toString()
  const token = localStorage.getItem(TOKEN_KEY)
  const response = await fetch(`/api${path}${query ? `?${query}` : ''}`, {
    method: 'GET',
    headers: token ? { Authorization: `Bearer ${token}` } : undefined
  })
  if (!response.ok) {
    let message = '文件下载失败'
    try {
      const body = (await response.json()) as { message?: string }
      message = body.message || message
    } catch {
      // 错误体不是 JSON 时使用默认提示。
    }
    throw new Error(message)
  }
  return response.blob()
}