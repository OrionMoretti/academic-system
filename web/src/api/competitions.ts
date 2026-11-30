/**
 * 模块 7「竞赛与竞赛学分」接口封装（/api/competitions/*）。
 *
 * 后端约定（docs/20 第 2、4 节 + jwc-academic competition 实体）：
 * - 分页统一返回 PageResult<T>，total/pageNum/pageSize 为字符串；
 * - ID / 学分在响应中统一按 string 接收；报名人数、获奖数等计数用 number；
 * - 列表行可能返回 camelCase（SQL 别名）或 snake_case（SELECT *），这里统一 normalize；
 * - 请求体中的 Long/Integer 需要发 JSON 数字，通过 toWire() 统一转换；
 * - 日期时间按后端 Jackson 配置传 `yyyy-MM-dd HH:mm:ss`，纯日期传 `yyyy-MM-dd`。
 */
import { request } from './http'
import type { PageResult } from './base'

type Dict = Record<string, unknown>

// ---------------------------------------------------------------------------
// 枚举（与 comp_* 表取值一致，仅用于类型约束；未知值统一按 string 兜底展示）
// ---------------------------------------------------------------------------

export type CompetitionType = 'COLLEGE' | 'MATH_MODEL' | 'DISCIPLINE' | 'OTHER'
export type CompetitionLevel = 'SCHOOL' | 'PROVINCIAL' | 'NATIONAL'
export type CompetitionStatus = 'DRAFT' | 'PUBLISHED' | 'SIGNING' | 'CLOSED' | 'FINISHED'
export type RegistrationStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELED'
export type AwardLevel = 'FIRST' | 'SECOND' | 'THIRD' | 'EXCELLENT'
export type AwardStatus = 'PENDING' | 'APPROVED' | 'REJECTED'
export type TeamRole = 'LEADER' | 'MEMBER' | 'INDIVIDUAL'
export type AuditDecision = 'APPROVE' | 'REJECT'

// ---------------------------------------------------------------------------
// 通用 normalize 工具（与 teaching.ts / exams.ts 保持同一口径）
// ---------------------------------------------------------------------------

function camelKey(key: string): string {
  return key.replace(/_([a-z0-9])/g, (_match, ch: string) => ch.toUpperCase())
}

function isPlainObject(value: unknown): value is Dict {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

/**
 * 递归把 snake_case 键名转成 camelCase；值保持原样。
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
  if (value === undefined) return false
  return toBool(value)
}

function toBool(value: unknown, fallback = false): boolean {
  if (typeof value === 'boolean') return value
  if (typeof value === 'number') return value !== 0
  if (typeof value === 'string') {
    const lower = value.trim().toLowerCase()
    if (['1', 'true', 'yes', 'y', 'ok', 'enabled', 'approved'].includes(lower)) return true
    if (['0', 'false', 'no', 'n', 'disabled'].includes(lower)) return false
  }
  return fallback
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

/** 请求体转换：ID 字段（xxxId / xxxIds / id）与已知数值字段转成 JSON 数字。 */
const WIRE_NUMBER_KEYS = new Set(['pageNum', 'pageSize', 'status', 'effectiveYear', 'year'])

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

/** 后端 options 数组可能是枚举码数组，也可能是 {value,label} / {code,name} 对象数组。 */
function normalizeOptionCodes(raw: unknown): string[] {
  const list = Array.isArray(raw) ? raw : isPlainObject(raw) ? normalizeList(raw) : []
  const codes: string[] = []
  for (const item of list) {
    if (typeof item === 'string' || typeof item === 'number') {
      codes.push(String(item))
      continue
    }
    const source = normalizeRow(item)
    const code = pickText(source, 'value', 'code', 'id', 'key')
    if (code) codes.push(code)
  }
  return codes
}

// ---------------------------------------------------------------------------
// 1. 竞赛项目
// ---------------------------------------------------------------------------

export interface CompetitionRow {
  id: string
  competitionCode: string
  competitionName: string
  competitionType: CompetitionType
  level: CompetitionLevel
  organizer: string
  signStartTime: string
  signEndTime: string
  competitionDate: string
  status: CompetitionStatus
  description: string
  attachmentFileId: string
  remark: string
  /** 报名人数（列表接口若一并返回则展示） */
  registrationCount: number
  /** 获奖数量（列表接口若一并返回则展示） */
  awardCount: number
  /** 后端按时间兜底计算的“当前可报名” */
  canRegister: boolean
  createTime: string
  [key: string]: unknown
}

export interface CompetitionQuery {
  pageNum?: number
  pageSize?: number
  keyword?: string
  competitionType?: string
  level?: string
  status?: string
}

export interface CompetitionSaveInput {
  competitionCode: string
  competitionName: string
  competitionType: string
  level: string
  organizer?: string
  signStartTime?: string
  signEndTime?: string
  competitionDate?: string
  description?: string
  remark?: string
}

export function normalizeCompetition(raw: unknown): CompetitionRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    competitionCode: pickText(source, 'competitionCode', 'code'),
    competitionName: pickText(source, 'competitionName', 'name'),
    competitionType: (pickText(source, 'competitionType', 'type') || 'OTHER') as CompetitionType,
    level: (pickText(source, 'level', 'competitionLevel') || 'SCHOOL') as CompetitionLevel,
    organizer: pickText(source, 'organizer', 'host'),
    signStartTime: pickText(source, 'signStartTime', 'signStart'),
    signEndTime: pickText(source, 'signEndTime', 'signEnd'),
    competitionDate: pickText(source, 'competitionDate', 'contestDate'),
    status: (pickText(source, 'status') || 'DRAFT') as CompetitionStatus,
    description: pickText(source, 'description', 'content'),
    attachmentFileId: pickText(source, 'attachmentFileId'),
    remark: pickText(source, 'remark'),
    registrationCount: pickNumber(
      source,
      'registrationCount',
      'registeredCount',
      'signUpCount',
      'registrationNum',
      'applyCount',
      // 后端列表 SQL 实际返回的是审核通过人数 approved_count
      'approvedCount'
    ),
    awardCount: pickNumber(source, 'awardCount', 'awardNum', 'winCount'),
    canRegister: pickBool(source, 'canRegister', 'registerable', 'eligible'),
    createTime: pickText(source, 'createTime')
  }
}

/** GET /api/competitions */
export function fetchCompetitions(query: CompetitionQuery = {}): Promise<PageResult<CompetitionRow>> {
  return request<PageResult<CompetitionRow>>({
    url: '/competitions',
    method: 'get',
    params: query
  }).then((raw) => normalizePage(raw, normalizeCompetition))
}

/** GET /api/competitions/{id} */
export function fetchCompetitionDetail(id: string): Promise<CompetitionRow> {
  return request<unknown>({ url: `/competitions/${id}`, method: 'get' }).then(normalizeCompetition)
}

/** POST /api/competitions */
export function createCompetition(payload: CompetitionSaveInput): Promise<CompetitionRow> {
  return request<unknown>({ url: '/competitions', method: 'post', data: toWire(payload) }).then(
    normalizeCompetition
  )
}

/** PUT /api/competitions/{id} */
export function updateCompetition(
  id: string,
  payload: CompetitionSaveInput
): Promise<CompetitionRow> {
  return request<unknown>({
    url: `/competitions/${id}`,
    method: 'put',
    data: toWire(payload)
  }).then(normalizeCompetition)
}

/** DELETE /api/competitions/{id} */
export function deleteCompetition(id: string): Promise<void> {
  return request<void>({ url: `/competitions/${id}`, method: 'delete' })
}

/** POST /api/competitions/{id}/publish */
export function publishCompetition(id: string): Promise<void> {
  return request<void>({ url: `/competitions/${id}/publish`, method: 'post' })
}

/** POST /api/competitions/{id}/close */
export function closeCompetition(id: string): Promise<void> {
  return request<void>({ url: `/competitions/${id}/close`, method: 'post' })
}

/** POST /api/competitions/{id}/finish */
export function finishCompetition(id: string): Promise<void> {
  return request<void>({ url: `/competitions/${id}/finish`, method: 'post' })
}

// ---------------------------------------------------------------------------
// 2. 竞赛报名（管理端）
// ---------------------------------------------------------------------------

export interface RegistrationRow {
  id: string
  competitionId: string
  competitionCode: string
  competitionName: string
  competitionType: CompetitionType
  competitionLevel: CompetitionLevel
  competitionDate: string
  signEndTime: string
  studentId: string
  studentNo: string
  studentName: string
  teamName: string
  teamRole: TeamRole
  advisorTeacherId: string
  advisorTeacherName: string
  contactPhone: string
  status: RegistrationStatus
  applyTime: string
  auditBy: string
  auditByName: string
  auditTime: string
  auditComment: string
  remark: string
  createTime: string
  [key: string]: unknown
}

export interface RegistrationQuery {
  pageNum?: number
  pageSize?: number
  keyword?: string
  status?: string
}

export interface RegistrationSaveInput {
  teamName?: string
  teamRole?: string
  advisorTeacherId?: string
  contactPhone?: string
  remark?: string
}

export interface AuditInput {
  decision: AuditDecision
  comment?: string
}

export function normalizeRegistration(raw: unknown): RegistrationRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id', 'registrationId'),
    competitionId: pickText(source, 'competitionId'),
    competitionCode: pickText(source, 'competitionCode'),
    competitionName: pickText(source, 'competitionName', 'competitionTitle'),
    competitionType: (pickText(source, 'competitionType') || 'OTHER') as CompetitionType,
    competitionLevel: (pickText(source, 'competitionLevel', 'level') ||
      'SCHOOL') as CompetitionLevel,
    competitionDate: pickText(source, 'competitionDate'),
    signEndTime: pickText(source, 'signEndTime', 'signEnd'),
    studentId: pickText(source, 'studentId'),
    studentNo: pickText(source, 'studentNo', 'studentCode', 'studentNumber', 'sno'),
    studentName: pickText(source, 'studentName', 'realName'),
    teamName: pickText(source, 'teamName'),
    teamRole: (pickText(source, 'teamRole') || 'INDIVIDUAL') as TeamRole,
    advisorTeacherId: pickText(source, 'advisorTeacherId'),
    advisorTeacherName: pickText(source, 'advisorTeacherName', 'advisorName', 'teacherName'),
    contactPhone: pickText(source, 'contactPhone', 'phone', 'mobile'),
    status: (pickText(source, 'status') || 'PENDING') as RegistrationStatus,
    applyTime: pickText(source, 'applyTime', 'createTime'),
    auditBy: pickText(source, 'auditBy'),
    auditByName: pickText(source, 'auditByName', 'auditUserName'),
    auditTime: pickText(source, 'auditTime'),
    // 后端审核意见写入 remark，列表未单独返回审核意见字段
    auditComment: pickText(source, 'auditComment', 'auditOpinion', 'comment', 'remark'),
    remark: pickText(source, 'remark'),
    createTime: pickText(source, 'createTime')
  }
}

/** GET /api/competitions/{id}/registrations */
export function fetchCompetitionRegistrations(
  competitionId: string,
  query: RegistrationQuery = {}
): Promise<PageResult<RegistrationRow>> {
  return request<PageResult<RegistrationRow>>({
    url: `/competitions/${competitionId}/registrations`,
    method: 'get',
    params: query
  }).then((raw) => normalizePage(raw, normalizeRegistration))
}

/** GET /api/competitions/registrations/{id} */
export function fetchRegistrationDetail(id: string): Promise<RegistrationRow> {
  return request<unknown>({ url: `/competitions/registrations/${id}`, method: 'get' }).then(
    normalizeRegistration
  )
}

/** POST /api/competitions/registrations/{id}/audit */
export function auditCompetitionRegistration(
  id: string,
  payload: AuditInput
): Promise<RegistrationRow> {
  return request<unknown>({
    url: `/competitions/registrations/${id}/audit`,
    method: 'post',
    data: { decision: payload.decision, comment: payload.comment }
  }).then(normalizeRegistration)
}

// ---------------------------------------------------------------------------
// 3. 竞赛统计 / 选项 / 可报名预检
// ---------------------------------------------------------------------------

export interface CompetitionStatistics {
  competitionId: string
  totalRegistrations: number
  pendingRegistrations: number
  approvedRegistrations: number
  rejectedRegistrations: number
  canceledRegistrations: number
  totalAwards: number
  pendingAwards: number
  approvedAwards: number
  rejectedAwards: number
  [key: string]: unknown
}

export function normalizeStatistics(raw: unknown): CompetitionStatistics {
  const source = normalizeRow(raw)
  const regNode = isPlainObject(source.registration) ? normalizeRow(source.registration) : source
  const awardNode = isPlainObject(source.award) ? normalizeRow(source.award) : source
  return {
    ...source,
    competitionId: pickText(source, 'competitionId', 'id'),
    totalRegistrations: pickNumber(
      regNode,
      'totalRegistrations',
      'registrationTotal',
      'registrationCount',
      'total',
      'signUpCount'
    ),
    pendingRegistrations: pickNumber(
      regNode,
      'pendingRegistrations',
      'pendingRegistrationCount',
      'pendingCount',
      'pending'
    ),
    approvedRegistrations: pickNumber(
      regNode,
      'approvedRegistrations',
      'approvedRegistrationCount',
      'approvedCount',
      'approved'
    ),
    rejectedRegistrations: pickNumber(
      regNode,
      'rejectedRegistrations',
      'rejectedRegistrationCount',
      'rejectedCount',
      'rejected'
    ),
    canceledRegistrations: pickNumber(
      regNode,
      'canceledRegistrations',
      'canceledRegistrationCount',
      'canceledCount',
      'canceled',
      'cancelledCount'
    ),
    totalAwards: pickNumber(awardNode, 'totalAwards', 'awardTotal', 'awardCount', 'totalAwardCount'),
    pendingAwards: pickNumber(awardNode, 'pendingAwards', 'pendingAwardCount'),
    approvedAwards: pickNumber(awardNode, 'approvedAwards', 'approvedAwardCount'),
    rejectedAwards: pickNumber(awardNode, 'rejectedAwards', 'rejectedAwardCount')
  }
}

/** GET /api/competitions/{id}/statistics */
export function fetchCompetitionStatistics(id: string): Promise<CompetitionStatistics> {
  return request<unknown>({ url: `/competitions/${id}/statistics`, method: 'get' }).then(
    normalizeStatistics
  )
}

export interface CompetitionOptions {
  competitionTypes: string[]
  levels: string[]
  awardLevels: string[]
  statuses: string[]
}

/** GET /api/competitions/options */
export function fetchCompetitionOptions(): Promise<CompetitionOptions> {
  return request<unknown>({ url: '/competitions/options', method: 'get' }).then((raw) => {
    const source = isPlainObject(raw) ? normalizeRow(raw) : {}
    return {
      competitionTypes: normalizeOptionCodes(source.competitionTypes),
      levels: normalizeOptionCodes(source.levels),
      awardLevels: normalizeOptionCodes(source.awardLevels),
      statuses: normalizeOptionCodes(source.statuses)
    }
  })
}

export interface CompetitionEligible {
  eligible: boolean
  reason: string
  registered: boolean
  hasAward: boolean
  competitionId: string
  [key: string]: unknown
}

export function normalizeEligible(raw: unknown): CompetitionEligible {
  if (typeof raw === 'boolean') {
    return {
      eligible: raw,
      reason: raw ? '' : '当前不可报名',
      registered: false,
      hasAward: false,
      competitionId: ''
    }
  }
  const source = normalizeRow(raw)
  const flag = pickValue(source, 'eligible', 'canRegister', 'allowRegister', 'allow', 'ok')
  return {
    ...source,
    eligible: flag === undefined ? true : toBool(flag),
    reason: pickText(source, 'reason', 'message', 'msg', 'tip', 'description'),
    registered: pickBool(source, 'registered', 'hasRegistered'),
    hasAward: pickBool(source, 'hasAward', 'awarded'),
    competitionId: pickText(source, 'competitionId', 'id')
  }
}

/** GET /api/competitions/{id}/eligible */
export function fetchCompetitionEligible(id: string): Promise<CompetitionEligible> {
  return request<unknown>({ url: `/competitions/${id}/eligible`, method: 'get' }).then(
    normalizeEligible
  )
}

// ---------------------------------------------------------------------------
// 4. 学生报名 / 我的竞赛
// ---------------------------------------------------------------------------

/** POST /api/competitions/{id}/registrations */
export function createCompetitionRegistration(
  competitionId: string,
  payload: RegistrationSaveInput
): Promise<RegistrationRow> {
  return request<unknown>({
    url: `/competitions/${competitionId}/registrations`,
    method: 'post',
    data: toWire(payload)
  }).then(normalizeRegistration)
}

/** GET /api/competitions/my/registrations */
export function fetchMyRegistrations(): Promise<RegistrationRow[]> {
  return request<unknown>({ url: '/competitions/my/registrations', method: 'get' }).then((raw) =>
    normalizeList(raw).map(normalizeRegistration)
  )
}

/** POST /api/competitions/registrations/{id}/cancel */
export function cancelCompetitionRegistration(id: string): Promise<void> {
  return request<void>({ url: `/competitions/registrations/${id}/cancel`, method: 'post' })
}

/** GET /api/competitions/my/awards 的返回是 { page: PageResult, credits: PageResult } */
export function fetchMyAwards(): Promise<AwardRow[]> {
  return request<unknown>({ url: '/competitions/my/awards', method: 'get' }).then((raw) => {
    const source = isPlainObject(raw) ? normalizeRow(raw) : {}
    // credits 里是按 sourceRefId（= 获奖 id）关联的认定记录，顺手标记获奖的折算状态
    const creditMap = new Map<string, MyCreditRow>()
    for (const item of normalizeList(source.credits).map(normalizeMyCredit)) {
      if (item.sourceRefId) creditMap.set(item.sourceRefId, item)
    }
    const listRaw = isPlainObject(source.page) ? source.page : raw
    return normalizeList(listRaw).map((item) => {
      const row = normalizeAward(item)
      const creditRow = creditMap.get(row.id)
      if (creditRow) {
        row.creditGenerated = true
        row.credit = creditRow.credits
        row.categoryId = creditRow.categoryId
        row.categoryName = creditRow.categoryName
      }
      return row
    })
  })
}

export interface MyCreditRow {
  id: string
  title: string
  competitionName: string
  awardName: string
  awardLevel: AwardLevel | ''
  /** 认定学分（DECIMAL(5,1)，按字符串接收） */
  credits: string
  categoryId: string
  categoryName: string
  sourceRefId: string
  status: string
  remark: string
  createTime: string
  [key: string]: unknown
}

export function normalizeMyCredit(raw: unknown): MyCreditRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id', 'recognitionId'),
    title: pickText(source, 'title', 'creditTitle', 'name'),
    competitionName: pickText(source, 'competitionName', 'competitionTitle', 'sourceName'),
    awardName: pickText(source, 'awardName', 'awardTitle'),
    awardLevel: (pickText(source, 'awardLevel') || '') as AwardLevel | '',
    credits: pickText(source, 'credits', 'credit', 'creditValue'),
    categoryId: pickText(source, 'categoryId'),
    categoryName: pickText(source, 'categoryName', 'category'),
    sourceRefId: pickText(source, 'sourceRefId', 'awardId'),
    status: pickText(source, 'status') || 'APPROVED',
    remark: pickText(source, 'remark'),
    createTime: pickText(source, 'createTime', 'recognitionTime', 'approveTime')
  }
}

/** GET /api/competitions/my/credits */
export function fetchMyCompetitionCredits(): Promise<MyCreditRow[]> {
  return request<unknown>({ url: '/competitions/my/credits', method: 'get' }).then((raw) =>
    normalizeList(raw).map(normalizeMyCredit)
  )
}

// ---------------------------------------------------------------------------
// 5. 获奖登记与管理
// ---------------------------------------------------------------------------

export interface AwardRow {
  id: string
  competitionId: string
  competitionCode: string
  competitionName: string
  competitionType: CompetitionType
  competitionLevel: CompetitionLevel
  studentId: string
  studentNo: string
  studentName: string
  registrationId: string
  awardLevel: AwardLevel
  awardName: string
  awardDate: string
  certificateNo: string
  certificateFileId: string
  status: AwardStatus
  auditBy: string
  auditByName: string
  auditTime: string
  auditComment: string
  /** 是否已折算学分（后端审核结果或列表 VO 返回） */
  creditGenerated: boolean
  /** 已折算学分（DECIMAL(5,1) 字符串） */
  credit: string
  categoryId: string
  categoryName: string
  remark: string
  createTime: string
  [key: string]: unknown
}

export interface AwardQuery {
  pageNum?: number
  pageSize?: number
  keyword?: string
  competitionId?: string
  status?: string
}

export interface AwardSaveInput {
  competitionId: string
  studentId: string
  registrationId?: string
  awardLevel: string
  awardName: string
  awardDate?: string
  certificateNo?: string
  certificateFileId?: string
  remark?: string
}

export function normalizeAward(raw: unknown): AwardRow {
  const source = normalizeRow(raw)
  const recognition = isPlainObject(source.recognition) ? normalizeRow(source.recognition) : {}
  // 详情接口的 credit 可能是认定记录对象 { id, credits, categoryId, title, status }，也可能是数字/字符串
  const creditNode = isPlainObject(source.credit) ? normalizeRow(source.credit) : {}
  const credit =
    (isPlainObject(source.credit)
      ? pickText(creditNode, 'credits', 'credit')
      : pickText(source, 'credit', 'credits', 'generatedCredit')) ||
    pickText(recognition, 'credit', 'credits')
  const flag = pickValue(source, 'creditGenerated', 'creditConverted', 'generated')
  const creditGenerated =
    flag !== undefined
      ? toBool(flag)
      : Boolean(credit) ||
        Boolean(pickText(creditNode, 'id')) ||
        Boolean(pickText(recognition, 'id', 'recognitionId'))
  return {
    ...source,
    id: pickText(source, 'id', 'awardId'),
    competitionId: pickText(source, 'competitionId'),
    competitionCode: pickText(source, 'competitionCode'),
    competitionName: pickText(source, 'competitionName', 'competitionTitle'),
    competitionType: (pickText(source, 'competitionType') || 'OTHER') as CompetitionType,
    competitionLevel: (pickText(source, 'competitionLevel', 'level') ||
      'SCHOOL') as CompetitionLevel,
    studentId: pickText(source, 'studentId'),
    studentNo: pickText(source, 'studentNo', 'studentCode', 'studentNumber', 'sno'),
    studentName: pickText(source, 'studentName', 'realName'),
    registrationId: pickText(source, 'registrationId'),
    awardLevel: (pickText(source, 'awardLevel') || 'FIRST') as AwardLevel,
    awardName: pickText(source, 'awardName'),
    awardDate: pickText(source, 'awardDate'),
    certificateNo: pickText(source, 'certificateNo'),
    certificateFileId: pickText(source, 'certificateFileId'),
    status: (pickText(source, 'status') || 'PENDING') as AwardStatus,
    auditBy: pickText(source, 'auditBy'),
    auditByName: pickText(source, 'auditByName', 'auditUserName'),
    auditTime: pickText(source, 'auditTime'),
    // 后端审核意见写入 remark，列表未单独返回审核意见字段
    auditComment: pickText(source, 'auditComment', 'auditOpinion', 'comment', 'remark'),
    creditGenerated,
    credit,
    categoryId:
      pickText(source, 'categoryId') ||
      pickText(creditNode, 'categoryId') ||
      pickText(recognition, 'categoryId'),
    categoryName: pickText(source, 'categoryName', 'category') || pickText(recognition, 'categoryName'),
    remark: pickText(source, 'remark'),
    createTime: pickText(source, 'createTime')
  }
}

export interface CreditConversionResult {
  generated: boolean
  credit: string
  categoryName: string
  message: string
  [key: string]: unknown
}

/** POST /api/competitions/awards/{id}/convert 的返回（{creditGenerated, credit, categoryName}）。 */
export function normalizeConversion(raw: unknown): CreditConversionResult {
  const source = normalizeRow(raw)
  const flag = pickValue(source, 'creditGenerated', 'generated', 'success')
  return {
    ...source,
    generated: flag === undefined ? Boolean(pickText(source, 'credit', 'credits')) : toBool(flag),
    credit: pickText(source, 'credit', 'credits'),
    categoryName: pickText(source, 'categoryName', 'category'),
    message: pickText(source, 'message', 'msg', 'reason')
  }
}

/** GET /api/competitions/awards */
export function fetchCompetitionAwards(query: AwardQuery = {}): Promise<PageResult<AwardRow>> {
  return request<PageResult<AwardRow>>({
    url: '/competitions/awards',
    method: 'get',
    params: query
  }).then((raw) => normalizePage(raw, normalizeAward))
}

/** GET /api/competitions/awards/{id} */
export function fetchCompetitionAwardDetail(id: string): Promise<AwardRow> {
  return request<unknown>({ url: `/competitions/awards/${id}`, method: 'get' }).then(normalizeAward)
}

/** POST /api/competitions/awards */
export function createCompetitionAward(payload: AwardSaveInput): Promise<AwardRow> {
  return request<unknown>({
    url: '/competitions/awards',
    method: 'post',
    data: toWire(payload)
  }).then(normalizeAward)
}

/** POST /api/competitions/awards/{id}/audit */
export function auditCompetitionAward(id: string, payload: AuditInput): Promise<AwardRow> {
  return request<unknown>({
    url: `/competitions/awards/${id}/audit`,
    method: 'post',
    data: { decision: payload.decision, comment: payload.comment }
  }).then(normalizeAward)
}

/** POST /api/competitions/awards/{id}/convert */
export function convertCompetitionAwardCredit(id: string): Promise<CreditConversionResult> {
  return request<unknown>({ url: `/competitions/awards/${id}/convert`, method: 'post' }).then(
    normalizeConversion
  )
}

// ---------------------------------------------------------------------------
// 6. 学分折算规则
// ---------------------------------------------------------------------------

export interface CreditRuleRow {
  id: string
  competitionType: CompetitionType
  competitionLevel: CompetitionLevel
  awardLevel: AwardLevel
  categoryId: string
  categoryName: string
  /** 折算学分（DECIMAL(5,1)，按字符串接收） */
  credit: string
  effectiveYear: string
  /** '1' 启用 / '0' 停用（TINYINT，统一转成字符串便于表单绑定） */
  status: string
  remark: string
  createTime: string
  [key: string]: unknown
}

export interface CreditRuleQuery {
  pageNum?: number
  pageSize?: number
  competitionType?: string
  status?: string
}

export interface CreditRuleSaveInput {
  competitionType: string
  competitionLevel: string
  awardLevel: string
  categoryId?: string
  credit: string
  effectiveYear: string
  status: string
  remark?: string
}

export interface CreditCalculateQuery {
  competitionType: string
  competitionLevel: string
  awardLevel: string
  year?: string
}

export interface CreditCalculateResult {
  matched: boolean
  ruleId: string
  competitionType: string
  competitionLevel: string
  awardLevel: string
  categoryId: string
  categoryName: string
  credit: string
  effectiveYear: string
  remark: string
  [key: string]: unknown
}

export interface CreditRuleOptions {
  competitionTypes: string[]
  competitionLevels: string[]
  awardLevels: string[]
}

function normalizeRuleStatus(value: unknown): string {
  if (value === null || value === undefined || value === '') return '1'
  if (typeof value === 'boolean') return value ? '1' : '0'
  const lower = String(value).trim().toLowerCase()
  if (['1', 'true', 'enabled', 'enable', 'normal'].includes(lower)) return '1'
  if (['0', 'false', 'disabled', 'disable', 'stopped'].includes(lower)) return '0'
  return String(value)
}

export function normalizeCreditRule(raw: unknown): CreditRuleRow {
  const source = normalizeRow(raw)
  return {
    ...source,
    id: pickText(source, 'id'),
    competitionType: (pickText(source, 'competitionType') || 'OTHER') as CompetitionType,
    competitionLevel: (pickText(source, 'competitionLevel', 'level') ||
      'SCHOOL') as CompetitionLevel,
    awardLevel: (pickText(source, 'awardLevel') || 'FIRST') as AwardLevel,
    categoryId: pickText(source, 'categoryId'),
    categoryName: pickText(source, 'categoryName', 'category'),
    credit: pickText(source, 'credit', 'credits'),
    effectiveYear: pickText(source, 'effectiveYear', 'year'),
    status: normalizeRuleStatus(pickValue(source, 'status')),
    remark: pickText(source, 'remark'),
    createTime: pickText(source, 'createTime')
  }
}

/** GET /api/competitions/credit-rules */
export function fetchCreditRules(
  query: CreditRuleQuery = {}
): Promise<PageResult<CreditRuleRow>> {
  return request<PageResult<CreditRuleRow>>({
    url: '/competitions/credit-rules',
    method: 'get',
    params: query
  }).then((raw) => normalizePage(raw, normalizeCreditRule))
}

/** POST /api/competitions/credit-rules */
export function createCreditRule(payload: CreditRuleSaveInput): Promise<CreditRuleRow> {
  return request<unknown>({
    url: '/competitions/credit-rules',
    method: 'post',
    data: toWire(payload)
  }).then(normalizeCreditRule)
}

/** PUT /api/competitions/credit-rules/{id} */
export function updateCreditRule(
  id: string,
  payload: CreditRuleSaveInput
): Promise<CreditRuleRow> {
  return request<unknown>({
    url: `/competitions/credit-rules/${id}`,
    method: 'put',
    data: toWire(payload)
  }).then(normalizeCreditRule)
}

/** DELETE /api/competitions/credit-rules/{id} */
export function deleteCreditRule(id: string): Promise<void> {
  return request<void>({ url: `/competitions/credit-rules/${id}`, method: 'delete' })
}

/** GET /api/competitions/credit-rules/calculate */
export function calculateCredit(query: CreditCalculateQuery): Promise<CreditCalculateResult> {
  return request<unknown>({
    url: '/competitions/credit-rules/calculate',
    method: 'get',
    params: {
      competitionType: query.competitionType,
      competitionLevel: query.competitionLevel,
      // docs/20 5.3 写作 level，提示词写作 competitionLevel：两者同时发送，后端取其一即可。
      level: query.competitionLevel,
      awardLevel: query.awardLevel,
      year: query.year
    }
  }).then((raw) => {
    const source = normalizeRow(raw)
    const flag = pickValue(source, 'matched', 'match', 'hit')
    const ruleId = pickText(source, 'ruleId', 'id')
    return {
      ...source,
      matched: flag === undefined ? Boolean(ruleId) || Boolean(pickText(source, 'credit')) : toBool(flag),
      ruleId,
      competitionType: pickText(source, 'competitionType', 'type'),
      competitionLevel: pickText(source, 'competitionLevel', 'level'),
      awardLevel: pickText(source, 'awardLevel'),
      categoryId: pickText(source, 'categoryId'),
      categoryName: pickText(source, 'categoryName', 'category'),
      credit: pickText(source, 'credit', 'credits'),
      effectiveYear: pickText(source, 'effectiveYear', 'year'),
      remark: pickText(source, 'remark')
    }
  })
}

/** GET /api/competitions/credit-rules/options */
export function fetchCreditRuleOptions(): Promise<CreditRuleOptions> {
  return request<unknown>({ url: '/competitions/credit-rules/options', method: 'get' }).then(
    (raw) => {
      const source = isPlainObject(raw) ? normalizeRow(raw) : {}
      return {
        competitionTypes: normalizeOptionCodes(
          source.competitionTypes ?? source.types ?? source.competitionTypeList
        ),
        competitionLevels: normalizeOptionCodes(
          source.competitionLevels ?? source.levels ?? source.competitionLevelList
        ),
        awardLevels: normalizeOptionCodes(source.awardLevels ?? source.awards ?? source.awardLevelList)
      }
    }
  )
}