/**
 * 模块 4：选课管理接口封装。
 *
 * 口径来源：docs/14-模块4-选课管理-设计确认.md §5（45 个端点）。
 * - 基准路径 /api（http.ts 已配置 baseURL），统一 Result<T>/PageResult<T>；
 * - ID、学分、金额一律按 string 处理，页面不做浮点运算；
 * - 字段兼容 camelCase / snake_case，分页兼容 records/list/items 三种包裹；
 * - 后端错误由 http.ts 拦截器统一提示并 reject，页面 catch 后只负责收尾 loading。
 */
import { request, TOKEN_KEY } from './http'

// ---------------------------------------------------------------------------
// 通用类型与归一化工具
// ---------------------------------------------------------------------------

export interface EnrollmentPage<T> {
  records: T[]
  total: string
  pageNum: string
  pageSize: string
}

export interface PageQuery {
  pageNum?: number | string
  pageSize?: number | string
}

export interface SelectOption<T extends string = string> {
  label: string
  value: T
}

export type TagType = 'primary' | 'success' | 'warning' | 'danger' | 'info'

type RawRecord = Record<string, unknown>

function asRecord(raw: unknown): RawRecord {
  return raw && typeof raw === 'object' && !Array.isArray(raw) ? (raw as RawRecord) : {}
}

export function pickText(source: RawRecord, ...keys: string[]): string {
  for (const key of keys) {
    const value = source[key]
    if (value === null || value === undefined) continue
    const text = String(value).trim()
    if (text) return text
  }
  return ''
}

function pickNumber(source: RawRecord, ...keys: string[]): number {
  for (const key of keys) {
    const value = source[key]
    if (value === null || value === undefined || value === '') continue
    const num = Number(value)
    if (Number.isFinite(num)) return num
  }
  return 0
}

function pickBool(source: RawRecord, ...keys: string[]): boolean {
  for (const key of keys) {
    const value = source[key]
    if (value === null || value === undefined || value === '') continue
    if (typeof value === 'boolean') return value
    const text = String(value).toLowerCase()
    return text === 'true' || text === '1' || text === 'y' || text === 'yes'
  }
  return false
}

function pickList(source: unknown, ...keys: string[]): RawRecord[] {
  if (Array.isArray(source)) return source as RawRecord[]
  const record = asRecord(source)
  for (const key of keys) {
    const value = record[key]
    if (Array.isArray(value)) return value as RawRecord[]
  }
  return []
}

function normalizeList<T>(raw: unknown, normalize: (item: RawRecord) => T, ...keys: string[]): T[] {
  return pickList(raw, 'records', 'list', 'items', 'rows', 'data', ...keys).map((item) =>
    normalize(asRecord(item))
  )
}

function normalizePage<T>(
  raw: unknown,
  normalize: (item: RawRecord) => T
): EnrollmentPage<T> {
  const source = asRecord(raw)
  const list = pickList(raw, 'records', 'list', 'items', 'rows')
  const records = list.map((item) => normalize(asRecord(item)))
  const total = pickText(source, 'total', 'totalCount', 'count') || String(records.length)
  const pageNum = pickText(source, 'pageNum', 'page', 'current') || '1'
  const pageSize = pickText(source, 'pageSize', 'size') || String(records.length || 20)
  return { records, total, pageNum, pageSize }
}

/** 有些列表接口后端可能直接返回数组，这里统一收成单页结构。 */
function pageOfList<T>(list: T[]): EnrollmentPage<T> {
  return {
    records: list,
    total: String(list.length),
    pageNum: '1',
    pageSize: String(list.length || 20)
  }
}

function normalizeAnyPage<T>(raw: unknown, normalize: (item: RawRecord) => T): EnrollmentPage<T> {
  if (Array.isArray(raw)) {
    return pageOfList(normalizeList(raw, normalize))
  }
  const source = asRecord(raw)
  if (Array.isArray(source.records) || Array.isArray(source.list) || Array.isArray(source.items)) {
    return normalizePage(source, normalize)
  }
  return pageOfList(normalizeList(source, normalize))
}

function wire<T extends object>(payload: T): RawRecord {
  const result: RawRecord = {}
  for (const [key, value] of Object.entries(payload)) {
    result[key] = value === undefined ? null : value
  }
  return result
}

function requestId(): string {
  const cryptoObj = globalThis.crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') return cryptoObj.randomUUID()
  return `${Date.now()}-${Math.random().toString(16).slice(2, 10)}`
}

/** 把后端文件流保存为本地文件；页面拿到 Blob 后可直接调用。 */
export function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

async function fetchBlob(path: string, params: Record<string, unknown>): Promise<Blob> {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') search.set(key, String(value))
  }
  const token = localStorage.getItem(TOKEN_KEY)
  const response = await fetch(`/api${path}?${search.toString()}`, {
    method: 'GET',
    headers: token ? { Authorization: `Bearer ${token}` } : undefined
  })
  if (!response.ok) {
    let message = '导出失败'
    try {
      const body = (await response.json()) as { message?: string }
      message = body.message || message
    } catch {
      // 文件流错误体不是 JSON 时忽略，使用默认提示。
    }
    throw new Error(message)
  }
  return response.blob()
}

// ---------------------------------------------------------------------------
// 状态/类型字典（与 docs/14 §3 状态机一致）
// ---------------------------------------------------------------------------

export type RoundStatus = 'DRAFT' | 'PUBLISHED' | 'RUNNING' | 'LOTTERY' | 'CLOSED'
export type RoundMode = 'FIRST_COME' | 'LOTTERY'
export type SelectionStatus = 'SUBMITTED' | 'SELECTED' | 'WAITLIST' | 'WITHDRAWN' | 'INVALID'
export type WithdrawApplyStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'
export type RetakeType = 'RETAKE' | 'SCORE_RETAKE' | 'SUPPLEMENT' | 'ENGLISH_REPLACE'
export type RetakeStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'
export type FeeBillStatus = 'UNPAID' | 'PARTIAL' | 'PAID'
export type TextbookOrderStatus = 'SUBMITTED' | 'CONFIRMED' | 'PICKED' | 'CANCELLED'

interface Meta {
  label: string
  tag: TagType
}

const ROUND_STATUS_META: Record<string, Meta> = {
  DRAFT: { label: '草稿', tag: 'info' },
  PUBLISHED: { label: '已发布', tag: 'primary' },
  RUNNING: { label: '进行中', tag: 'success' },
  LOTTERY: { label: '待开奖', tag: 'warning' },
  CLOSED: { label: '已关闭', tag: 'info' }
}

const ROUND_MODE_META: Record<string, Meta> = {
  FIRST_COME: { label: '先到先得', tag: 'success' },
  LOTTERY: { label: '抽签', tag: 'warning' }
}

const SELECTION_STATUS_META: Record<string, Meta> = {
  SUBMITTED: { label: '已提交志愿', tag: 'warning' },
  SELECTED: { label: '已选中', tag: 'success' },
  WAITLIST: { label: '候补中', tag: 'primary' },
  WITHDRAWN: { label: '已退选', tag: 'info' },
  INVALID: { label: '未选中', tag: 'info' }
}

const WITHDRAW_STATUS_META: Record<string, Meta> = {
  PENDING: { label: '待审批', tag: 'warning' },
  APPROVED: { label: '已通过', tag: 'success' },
  REJECTED: { label: '已驳回', tag: 'danger' },
  CANCELLED: { label: '已撤回', tag: 'info' }
}

const RETAKE_STATUS_META: Record<string, Meta> = {
  PENDING: { label: '待审核', tag: 'warning' },
  APPROVED: { label: '已通过', tag: 'success' },
  REJECTED: { label: '已驳回', tag: 'danger' },
  CANCELLED: { label: '已取消', tag: 'info' }
}

const FEE_STATUS_META: Record<string, Meta> = {
  UNPAID: { label: '未缴费', tag: 'danger' },
  PARTIAL: { label: '部分缴费', tag: 'warning' },
  PAID: { label: '已缴清', tag: 'success' }
}

const TEXTBOOK_STATUS_META: Record<string, Meta> = {
  SUBMITTED: { label: '已提交', tag: 'warning' },
  CONFIRMED: { label: '已确认', tag: 'primary' },
  PICKED: { label: '已领取', tag: 'success' },
  CANCELLED: { label: '已取消', tag: 'info' }
}

const APPLY_TYPE_META: Record<string, Meta> = {
  NORMAL: { label: '普通选课', tag: 'primary' },
  RETAKE: { label: '重修', tag: 'warning' },
  SCORE_RETAKE: { label: '刷分', tag: 'warning' },
  SUPPLEMENT: { label: '补修', tag: 'info' },
  ENGLISH_REPLACE: { label: '英语替换', tag: 'info' }
}

const BILL_TYPE_META: Record<string, Meta> = {
  TUITION: { label: '学费预收', tag: 'primary' },
  RETAKE: { label: '重修费', tag: 'warning' }
}

function metaOf(map: Record<string, Meta>, value: string | null | undefined): Meta {
  if (!value) return { label: '—', tag: 'info' }
  return map[value] ?? { label: value, tag: 'info' }
}

export const roundStatusMeta = (value?: string | null): Meta => metaOf(ROUND_STATUS_META, value)
export const roundModeMeta = (value?: string | null): Meta => metaOf(ROUND_MODE_META, value)
export const selectionStatusMeta = (value?: string | null): Meta => metaOf(SELECTION_STATUS_META, value)
export const withdrawStatusMeta = (value?: string | null): Meta => metaOf(WITHDRAW_STATUS_META, value)
export const retakeStatusMeta = (value?: string | null): Meta => metaOf(RETAKE_STATUS_META, value)
export const feeStatusMeta = (value?: string | null): Meta => metaOf(FEE_STATUS_META, value)
export const textbookStatusMeta = (value?: string | null): Meta => metaOf(TEXTBOOK_STATUS_META, value)
export const applyTypeMeta = (value?: string | null): Meta => metaOf(APPLY_TYPE_META, value)
export const billTypeMeta = (value?: string | null): Meta => metaOf(BILL_TYPE_META, value)

export const ROUND_STATUS_OPTIONS: SelectOption[] = [
  { label: '草稿', value: 'DRAFT' },
  { label: '已发布', value: 'PUBLISHED' },
  { label: '进行中', value: 'RUNNING' },
  { label: '待开奖', value: 'LOTTERY' },
  { label: '已关闭', value: 'CLOSED' }
]

export const ROUND_MODE_OPTIONS: SelectOption[] = [
  { label: '先到先得', value: 'FIRST_COME' },
  { label: '抽签', value: 'LOTTERY' }
]

export const ROUND_TYPE_OPTIONS: SelectOption[] = [
  { label: '必修轮次', value: 'REQUIRED' },
  { label: '选修轮次', value: 'ELECTIVE' },
  { label: '公共选修', value: 'PUBLIC_ELECTIVE' },
  { label: '专业选修', value: 'MAJOR_ELECTIVE' },
  { label: '重修轮次', value: 'RETAKE' },
  { label: '综合轮次', value: 'ALL' }
]

export const SELECTION_STATUS_OPTIONS: SelectOption[] = [
  { label: '已提交志愿', value: 'SUBMITTED' },
  { label: '已选中', value: 'SELECTED' },
  { label: '候补中', value: 'WAITLIST' },
  { label: '已退选', value: 'WITHDRAWN' },
  { label: '未选中', value: 'INVALID' }
]

export const WITHDRAW_STATUS_OPTIONS: SelectOption[] = [
  { label: '待审批', value: 'PENDING' },
  { label: '已通过', value: 'APPROVED' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '已撤回', value: 'CANCELLED' }
]

export const SELECTION_APPLY_TYPE_OPTIONS: SelectOption[] = [
  { label: '普通选课', value: 'NORMAL' },
  { label: '重修', value: 'RETAKE' },
  { label: '刷分', value: 'SCORE_RETAKE' },
  { label: '补修', value: 'SUPPLEMENT' },
  { label: '英语替换', value: 'ENGLISH_REPLACE' }
]

export const RETAKE_TYPE_OPTIONS: SelectOption[] = [
  { label: '重修（不及格）', value: 'RETAKE' },
  { label: '刷分（已及格重考）', value: 'SCORE_RETAKE' },
  { label: '补修', value: 'SUPPLEMENT' },
  { label: '英语替换', value: 'ENGLISH_REPLACE' }
]

export const RETAKE_STATUS_OPTIONS: SelectOption[] = [
  { label: '待审核', value: 'PENDING' },
  { label: '已通过', value: 'APPROVED' },
  { label: '已驳回', value: 'REJECTED' },
  { label: '已取消', value: 'CANCELLED' }
]

export const FEE_BILL_STATUS_OPTIONS: SelectOption[] = [
  { label: '未缴费', value: 'UNPAID' },
  { label: '部分缴费', value: 'PARTIAL' },
  { label: '已缴清', value: 'PAID' }
]

export const TEXTBOOK_STATUS_OPTIONS: SelectOption[] = [
  { label: '已提交', value: 'SUBMITTED' },
  { label: '已确认', value: 'CONFIRMED' },
  { label: '已领取', value: 'PICKED' },
  { label: '已取消', value: 'CANCELLED' }
]

export const PAYMENT_METHOD_OPTIONS: SelectOption[] = [
  { label: '现金', value: 'CASH' },
  { label: '银行转账', value: 'BANK' },
  { label: '支付宝', value: 'ALIPAY' },
  { label: '微信支付', value: 'WECHAT' },
  { label: '其他', value: 'OTHER' }
]

export const ROUND_SCOPE_TYPE_OPTIONS: SelectOption[] = [
  { label: '全校', value: 'ALL' },
  { label: '年级', value: 'GRADE' },
  { label: '专业', value: 'MAJOR' },
  { label: '专业方向', value: 'DIRECTION' },
  { label: '行政班', value: 'CLASS' }
]

// ---------------------------------------------------------------------------
// 1. 轮次与可选教学班（13）
// ---------------------------------------------------------------------------

export interface RoundQuery extends PageQuery {
  termId?: string
  status?: string
  mode?: string
  keyword?: string
}

export interface RoundRecord {
  id: string
  termId: string
  termName: string
  roundCode: string
  roundName: string
  roundType: string
  mode: string
  scopeDesc: string
  startTime: string
  endTime: string
  lotteryTime: string
  withdrawStartTime: string
  withdrawEndTime: string
  maxCredits: string
  minCredits: string
  allowWithdraw: boolean
  sortNo: number
  status: string
  classCount: number
  selectedCount: number
  totalCapacity: number
  remark: string
  createdAt: string
}

export interface RoundSaveInput {
  termId: string
  roundCode: string
  roundName: string
  roundType: string
  mode: string
  scopeDesc: string
  startTime: string
  endTime: string
  lotteryTime: string
  withdrawStartTime: string
  withdrawEndTime: string
  maxCredits: string
  minCredits: string
  allowWithdraw: boolean
  sortNo: number
}

export interface RoundScopeItem {
  id: string
  scopeType: string
  refId: string
  refName: string
  remark: string
}

export interface RoundScopeInput {
  scopeType: string
  refId: string
  remark: string
}

export interface RoundClassItem {
  id: string
  classId: string
  classCode: string
  className: string
  courseName: string
  courseCode: string
  credit: string
  teacherNames: string
  capacity: number
  capacityLimit: number
  reservedSeats: number
  selectedCount: number
  available: number
  sortNo: number
}

export interface RoundClassInput {
  classId: string
  capacityLimit: number
  reservedSeats: number
  sortNo: number
}

function normalizeRound(raw: RawRecord): RoundRecord {
  const capacity = pickNumber(raw, 'totalCapacity', 'capacity', 'classCapacity')
  const selected = pickNumber(raw, 'selectedCount', 'selected')
  return {
    id: pickText(raw, 'id', 'roundId'),
    termId: pickText(raw, 'termId'),
    termName: pickText(raw, 'termName'),
    roundCode: pickText(raw, 'roundCode', 'code'),
    roundName: pickText(raw, 'roundName', 'name'),
    roundType: pickText(raw, 'roundType'),
    mode: pickText(raw, 'mode'),
    scopeDesc: pickText(raw, 'scopeDesc', 'scopeDescription'),
    startTime: pickText(raw, 'startTime'),
    endTime: pickText(raw, 'endTime'),
    lotteryTime: pickText(raw, 'lotteryTime'),
    withdrawStartTime: pickText(raw, 'withdrawStartTime'),
    withdrawEndTime: pickText(raw, 'withdrawEndTime'),
    maxCredits: pickText(raw, 'maxCredits'),
    minCredits: pickText(raw, 'minCredits'),
    allowWithdraw: pickBool(raw, 'allowWithdraw'),
    sortNo: pickNumber(raw, 'sortNo', 'sort'),
    status: pickText(raw, 'status'),
    classCount: pickNumber(raw, 'classCount', 'classNum'),
    selectedCount: selected,
    totalCapacity: capacity || selected,
    remark: pickText(raw, 'remark'),
    createdAt: pickText(raw, 'createdAt', 'createTime')
  }
}

/** GET /enrollment/rounds 轮次分页。 */
export function fetchRounds(query: RoundQuery = {}): Promise<EnrollmentPage<RoundRecord>> {
  return request<unknown>({ url: '/enrollment/rounds', method: 'get', params: query }).then((raw) =>
    normalizePage(raw, normalizeRound)
  )
}

/** GET /enrollment/rounds/{id} 轮次详情。 */
export function fetchRoundDetail(id: string): Promise<RoundRecord> {
  return request<unknown>({ url: `/enrollment/rounds/${id}`, method: 'get' }).then((raw) =>
    normalizeRound(asRecord(raw))
  )
}

/** GET /enrollment/rounds/active 当前学生可参与轮次。 */
export function fetchActiveRounds(): Promise<RoundRecord[]> {
  return request<unknown>({ url: '/enrollment/rounds/active', method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeRound, 'rounds')
  )
}

/** POST /enrollment/rounds 新建轮次（草稿）。 */
export function createRound(payload: RoundSaveInput): Promise<RoundRecord> {
  return request<unknown>({ url: '/enrollment/rounds', method: 'post', data: wire(payload) }).then(
    (raw) => normalizeRound(asRecord(raw))
  )
}

/** PUT /enrollment/rounds/{id} 修改草稿。 */
export function updateRound(id: string, payload: RoundSaveInput): Promise<RoundRecord> {
  return request<unknown>({
    url: `/enrollment/rounds/${id}`,
    method: 'put',
    data: wire(payload)
  }).then((raw) => normalizeRound(asRecord(raw)))
}

/** DELETE /enrollment/rounds/{id} 删除草稿。 */
export function deleteRound(id: string): Promise<void> {
  return request<void>({ url: `/enrollment/rounds/${id}`, method: 'delete' })
}

/** POST /enrollment/rounds/{id}/publish 发布轮次。 */
export function publishRound(id: string): Promise<void> {
  return request<void>({ url: `/enrollment/rounds/${id}/publish`, method: 'post' })
}

/** POST /enrollment/rounds/{id}/close 关闭轮次。 */
export function closeRound(id: string): Promise<void> {
  return request<void>({ url: `/enrollment/rounds/${id}/close`, method: 'post' })
}

function normalizeScope(raw: RawRecord): RoundScopeItem {
  return {
    id: pickText(raw, 'id'),
    scopeType: pickText(raw, 'scopeType'),
    refId: pickText(raw, 'refId'),
    refName: pickText(raw, 'refName', 'name'),
    remark: pickText(raw, 'remark')
  }
}

/** GET /enrollment/rounds/{id}/scopes 适用范围。 */
export function fetchRoundScopes(roundId: string): Promise<RoundScopeItem[]> {
  return request<unknown>({ url: `/enrollment/rounds/${roundId}/scopes`, method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeScope, 'scopes')
  )
}

/** PUT /enrollment/rounds/{id}/scopes 批量替换范围。 */
export function saveRoundScopes(roundId: string, scopes: RoundScopeInput[]): Promise<void> {
  return request<void>({
    url: `/enrollment/rounds/${roundId}/scopes`,
    method: 'put',
    data: wire({ scopes })
  })
}

function normalizeRoundClass(raw: RawRecord): RoundClassItem {
  const capacity = pickNumber(raw, 'capacity', 'roundCapacity', 'classCapacity')
  const selected = pickNumber(raw, 'selectedCount')
  const reserved = pickNumber(raw, 'reservedSeats')
  const available = pickNumber(raw, 'available') || capacity - selected - reserved
  return {
    id: pickText(raw, 'id', 'roundClassId'),
    classId: pickText(raw, 'classId', 'id'),
    classCode: pickText(raw, 'classCode'),
    className: pickText(raw, 'className', 'name'),
    courseName: pickText(raw, 'courseName'),
    courseCode: pickText(raw, 'courseCode'),
    credit: pickText(raw, 'credit'),
    teacherNames: pickText(raw, 'teacherNames', 'teacherName'),
    capacity,
    capacityLimit: pickNumber(raw, 'capacityLimit'),
    reservedSeats: reserved,
    selectedCount: selected,
    available: available < 0 ? 0 : available,
    sortNo: pickNumber(raw, 'sortNo', 'sort')
  }
}

/** GET /enrollment/rounds/{id}/classes 本轮开放教学班。 */
export function fetchRoundClasses(roundId: string): Promise<RoundClassItem[]> {
  return request<unknown>({ url: `/enrollment/rounds/${roundId}/classes`, method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeRoundClass, 'classes')
  )
}

/** PUT /enrollment/rounds/{id}/classes 批量设置开放班级/容量/预留座位。 */
export function saveRoundClasses(roundId: string, classes: RoundClassInput[]): Promise<void> {
  return request<void>({
    url: `/enrollment/rounds/${roundId}/classes`,
    method: 'put',
    data: wire({ classes })
  })
}

export interface RoundClassStat {
  classId: string
  classCode: string
  className: string
  courseName: string
  teacherNames: string
  capacity: number
  selectedCount: number
  available: number
  reservedSeats: number
  applyCount: number
  waitlistCount: number
  heat: number
}

export interface RoundStatistics {
  roundId: string
  roundName: string
  roundStatus: string
  mode: string
  classCount: number
  totalCapacity: number
  selectedCount: number
  available: number
  applyCount: number
  waitlistCount: number
  classes: RoundClassStat[]
}

function normalizeClassStat(raw: RawRecord): RoundClassStat {
  const capacity = pickNumber(raw, 'capacity', 'totalCapacity', 'roundCapacity')
  const selected = pickNumber(raw, 'selectedCount')
  const available = pickNumber(raw, 'available') || capacity - selected - pickNumber(raw, 'reservedSeats')
  const applyCount = pickNumber(raw, 'applyCount', 'appliedCount', 'choiceCount', 'submittedCount')
  const heat = pickNumber(raw, 'heat', 'heatRate', 'rate') || (capacity > 0 ? (selected / capacity) * 100 : 0)
  return {
    classId: pickText(raw, 'classId'),
    classCode: pickText(raw, 'classCode'),
    className: pickText(raw, 'className', 'classCodeName'),
    courseName: pickText(raw, 'courseName'),
    teacherNames: pickText(raw, 'teacherNames', 'teacherName'),
    capacity,
    selectedCount: selected,
    available: available < 0 ? 0 : available,
    reservedSeats: pickNumber(raw, 'reservedSeats'),
    applyCount,
    waitlistCount: pickNumber(raw, 'waitlistCount', 'waitCount'),
    heat: Math.round(heat * 10) / 10
  }
}

/** GET /enrollment/rounds/{id}/statistics 轮次选课统计（余量/人数/热度）。 */
export function fetchRoundStatistics(roundId: string): Promise<RoundStatistics> {
  return request<unknown>({ url: `/enrollment/rounds/${roundId}/statistics`, method: 'get' }).then(
    (raw) => {
      const source = asRecord(raw)
      const rawClasses = pickList(source, 'classes', 'classStats', 'items', 'records')
      const classes = rawClasses.map((item) => normalizeClassStat(asRecord(item)))
      const totalCapacity =
        pickNumber(source, 'totalCapacity', 'capacity') ||
        classes.reduce((sum, item) => sum + item.capacity, 0)
      const selectedCount =
        pickNumber(source, 'selectedCount') || classes.reduce((sum, item) => sum + item.selectedCount, 0)
      return {
        roundId: pickText(source, 'roundId') || roundId,
        roundName: pickText(source, 'roundName'),
        roundStatus: pickText(source, 'roundStatus', 'status'),
        mode: pickText(source, 'mode'),
        classCount: pickNumber(source, 'classCount') || classes.length,
        totalCapacity,
        selectedCount,
        available: Math.max(0, pickNumber(source, 'available') || totalCapacity - selectedCount),
        applyCount:
          pickNumber(source, 'applyCount', 'choiceCount') ||
          classes.reduce((sum, item) => sum + item.applyCount, 0),
        waitlistCount:
          pickNumber(source, 'waitlistCount') ||
          classes.reduce((sum, item) => sum + item.waitlistCount, 0),
        classes
      }
    }
  )
}

// ---------------------------------------------------------------------------
// 2. 可选教学班与选课/退选（9）
// ---------------------------------------------------------------------------

export interface OfferingQuery {
  termId?: string
  roundId?: string
  keyword?: string
}

export interface OfferingRecord {
  classId: string
  classCode: string
  classCodeName: string
  className: string
  courseId: string
  courseCode: string
  courseName: string
  credit: string
  teacherNames: string
  timeText: string
  capacity: number
  selectedCount: number
  available: number
  reservedSeats: number
  roundId: string
  roundName: string
  conflict: boolean
  conflictText: string
}

function normalizeOffering(raw: RawRecord): OfferingRecord {
  const capacity = pickNumber(raw, 'capacity')
  const selected = pickNumber(raw, 'selectedCount')
  const reserved = pickNumber(raw, 'reservedSeats')
  const available = pickNumber(raw, 'available') || capacity - selected - reserved
  const rawConflict = raw.conflict
  let conflict = false
  let conflictText = ''
  if (Array.isArray(rawConflict)) {
    conflict = rawConflict.length > 0
    conflictText = rawConflict.map((item) => String(item)).join('；')
  } else if (typeof rawConflict === 'string') {
    conflict = rawConflict.trim() !== '' && rawConflict !== 'false'
    conflictText = rawConflict
  } else if (typeof rawConflict === 'boolean') {
    conflict = rawConflict
  }
  return {
    classId: pickText(raw, 'classId'),
    classCode: pickText(raw, 'classCode'),
    classCodeName: pickText(raw, 'classCodeName'),
    className: pickText(raw, 'className'),
    courseId: pickText(raw, 'courseId'),
    courseCode: pickText(raw, 'courseCode'),
    courseName: pickText(raw, 'courseName'),
    credit: pickText(raw, 'credit'),
    teacherNames: pickText(raw, 'teacherNames', 'teacherName'),
    timeText: pickText(raw, 'timeText', 'time', 'scheduleText'),
    capacity,
    selectedCount: selected,
    available: available < 0 ? 0 : available,
    reservedSeats: reserved,
    roundId: pickText(raw, 'roundId'),
    roundName: pickText(raw, 'roundName'),
    conflict,
    conflictText
  }
}

/** GET /enrollment/offerings 学生可选教学班。 */
export function fetchOfferings(query: OfferingQuery = {}): Promise<OfferingRecord[]> {
  return request<unknown>({ url: '/enrollment/offerings', method: 'get', params: query }).then((raw) =>
    normalizeList(raw, normalizeOffering, 'offerings')
  )
}

/** GET /enrollment/offerings/{classId} 教学班详情（教师/时间/余量）。 */
export function fetchOfferingDetail(classId: string): Promise<OfferingRecord> {
  return request<unknown>({ url: `/enrollment/offerings/${classId}`, method: 'get' }).then((raw) =>
    normalizeOffering(asRecord(raw))
  )
}

export interface SelectionCheckInput {
  roundId: string
  classId: string
  applyType: string
  choiceNo?: number
}

export interface SelectionReason {
  code: string
  message: string
}

export interface SelectionCheckResult {
  pass: boolean
  reasons: SelectionReason[]
  creditBefore: string
  creditAfter: string
  available: number
}

/** POST /enrollment/selections/check 选课资格预检。 */
export function checkSelection(payload: SelectionCheckInput): Promise<SelectionCheckResult> {
  return request<unknown>({
    url: '/enrollment/selections/check',
    method: 'post',
    data: wire(payload)
  }).then((raw) => {
    const source = asRecord(raw)
    const reasons = pickList(source, 'reasons', 'items', 'errors').map((item) => {
      const reason = asRecord(item)
      return {
        code: pickText(reason, 'code', 'reasonCode'),
        message: pickText(reason, 'message', 'reason', 'msg')
      }
    })
    return {
      pass: pickBool(source, 'pass', 'passed') || (raw === true && reasons.length === 0),
      reasons,
      creditBefore: pickText(source, 'creditBefore'),
      creditAfter: pickText(source, 'creditAfter'),
      available: pickNumber(source, 'available')
    }
  })
}

export interface SelectionRecord {
  id: string
  classId: string
  classCode: string
  courseId: string
  courseCode: string
  courseName: string
  credit: string
  teacherNames: string
  timeText: string
  roundId: string
  roundName: string
  applyType: string
  status: string
  choiceNo: number
  waitNo: number
  selectedTime: string
  feeStatus: string
  canWithdraw: boolean
}

export interface SelectionCreateInput {
  roundId: string
  classId: string
  applyType: string
  choiceNo?: number
}

export interface SelectionQuery {
  termId?: string
  status?: string
}

function normalizeSelection(raw: RawRecord): SelectionRecord {
  return {
    id: pickText(raw, 'id', 'selectionId'),
    classId: pickText(raw, 'classId'),
    classCode: pickText(raw, 'classCode'),
    courseId: pickText(raw, 'courseId'),
    courseCode: pickText(raw, 'courseCode'),
    courseName: pickText(raw, 'courseName'),
    credit: pickText(raw, 'credit'),
    teacherNames: pickText(raw, 'teacherNames', 'teacherName'),
    timeText: pickText(raw, 'timeText', 'time', 'scheduleText'),
    roundId: pickText(raw, 'roundId'),
    roundName: pickText(raw, 'roundName'),
    applyType: pickText(raw, 'applyType') || 'NORMAL',
    status: pickText(raw, 'status'),
    choiceNo: pickNumber(raw, 'choiceNo'),
    waitNo: pickNumber(raw, 'waitNo'),
    selectedTime: pickText(raw, 'selectedTime', 'createdAt', 'createTime'),
    feeStatus: pickText(raw, 'feeStatus'),
    canWithdraw: pickBool(raw, 'canWithdraw') || pickBool(raw, 'withdrawable')
  }
}

/** POST /enrollment/selections 选课（抽签轮次需 choiceNo，带 X-Request-Id 幂等）。 */
export function createSelection(payload: SelectionCreateInput): Promise<SelectionRecord> {
  return request<unknown>({
    url: '/enrollment/selections',
    method: 'post',
    data: wire(payload),
    headers: { 'X-Request-Id': requestId() }
  }).then((raw) => normalizeSelection(asRecord(raw)))
}

/** GET /enrollment/selections 我的选课。 */
export function fetchSelections(query: SelectionQuery = {}): Promise<SelectionRecord[]> {
  return request<unknown>({ url: '/enrollment/selections', method: 'get', params: query }).then((raw) =>
    normalizeList(raw, normalizeSelection, 'selections')
  )
}

/** GET /enrollment/selections/{id} 选课详情。 */
export function fetchSelectionDetail(id: string): Promise<SelectionRecord> {
  return request<unknown>({ url: `/enrollment/selections/${id}`, method: 'get' }).then((raw) =>
    normalizeSelection(asRecord(raw))
  )
}

export interface WithdrawApplyInput {
  reason: string
}

/** POST /enrollment/selections/{id}/withdraw 提交退选申请。 */
export function submitWithdrawApply(selectionId: string, payload: WithdrawApplyInput): Promise<void> {
  return request<void>({
    url: `/enrollment/selections/${selectionId}/withdraw`,
    method: 'post',
    data: wire(payload)
  })
}

/** DELETE /enrollment/selections/{id} 直接退选（仅未开始上课且参数允许时）。 */
export function withdrawSelection(id: string): Promise<void> {
  return request<void>({ url: `/enrollment/selections/${id}`, method: 'delete' })
}

export interface WithdrawApplyQuery extends PageQuery {
  status?: string
  roundId?: string
  keyword?: string
}

export interface WithdrawApplyRecord {
  id: string
  applyNo: string
  selectionId: string
  roundId: string
  roundName: string
  classId: string
  classCode: string
  courseName: string
  studentId: string
  studentNo: string
  studentName: string
  className: string
  majorName: string
  reason: string
  status: string
  applyTime: string
  auditTime: string
  auditorName: string
  rejectReason: string
}

function normalizeWithdrawApply(raw: RawRecord): WithdrawApplyRecord {
  return {
    id: pickText(raw, 'id', 'applyId'),
    applyNo: pickText(raw, 'applyNo'),
    selectionId: pickText(raw, 'selectionId'),
    roundId: pickText(raw, 'roundId'),
    roundName: pickText(raw, 'roundName'),
    classId: pickText(raw, 'classId'),
    classCode: pickText(raw, 'classCode'),
    courseName: pickText(raw, 'courseName'),
    studentId: pickText(raw, 'studentId'),
    studentNo: pickText(raw, 'studentNo'),
    studentName: pickText(raw, 'studentName', 'name'),
    className: pickText(raw, 'className'),
    majorName: pickText(raw, 'majorName'),
    reason: pickText(raw, 'reason', 'applyReason'),
    status: pickText(raw, 'status'),
    applyTime: pickText(raw, 'applyTime', 'createdAt', 'createTime'),
    auditTime: pickText(raw, 'auditTime'),
    auditorName: pickText(raw, 'auditorName', 'auditor'),
    rejectReason: pickText(raw, 'rejectReason', 'auditRemark')
  }
}

/** GET /enrollment/withdraw-applies 退选申请分页（学生看本人/教务看全部）。 */
export function fetchWithdrawApplies(
  query: WithdrawApplyQuery = {}
): Promise<EnrollmentPage<WithdrawApplyRecord>> {
  return request<unknown>({ url: '/enrollment/withdraw-applies', method: 'get', params: query }).then(
    (raw) => normalizeAnyPage(raw, normalizeWithdrawApply)
  )
}

export interface WithdrawAuditInput {
  approved: boolean
  rejectReason?: string
}

/**
 * POST /enrollment/withdraw-applies/{id}/audit
 *
 * 说明：docs/14 §5.2 只列出退选申请查询接口，但 §9.1 与 M4-11 明确要求
 * “退选审批：通过/驳回、释放名额”，此处按与重修审核一致的 REST 风格补充该端点，
 * 待后端实现时确认路径（若后端定为 PUT /status，只需改这一处）。
 */
export function auditWithdrawApply(id: string, payload: WithdrawAuditInput): Promise<void> {
  return request<void>({
    url: `/enrollment/withdraw-applies/${id}/audit`,
    method: 'post',
    data: wire(payload)
  })
}

// ---------------------------------------------------------------------------
// 3. 抽签（2）
// ---------------------------------------------------------------------------

export interface LotteryResultQuery {
  roundId?: string
  classId?: string
}

export interface LotteryResultRecord {
  id: string
  roundId: string
  roundName: string
  classId: string
  classCode: string
  courseName: string
  studentId: string
  studentNo: string
  studentName: string
  choiceNo: number
  resultStatus: string
  waitNo: number
  randomNo: string
  drawBatchNo: string
  createdAt: string
}

function normalizeLotteryResult(raw: RawRecord): LotteryResultRecord {
  return {
    id: pickText(raw, 'id'),
    roundId: pickText(raw, 'roundId'),
    roundName: pickText(raw, 'roundName'),
    classId: pickText(raw, 'classId'),
    classCode: pickText(raw, 'classCode'),
    courseName: pickText(raw, 'courseName'),
    studentId: pickText(raw, 'studentId'),
    studentNo: pickText(raw, 'studentNo'),
    studentName: pickText(raw, 'studentName', 'name'),
    choiceNo: pickNumber(raw, 'choiceNo'),
    resultStatus: pickText(raw, 'resultStatus', 'result', 'status'),
    waitNo: pickNumber(raw, 'waitNo'),
    randomNo: pickText(raw, 'randomNo'),
    drawBatchNo: pickText(raw, 'drawBatchNo', 'batchNo'),
    createdAt: pickText(raw, 'createdAt', 'createTime')
  }
}

/** GET /enrollment/lottery-results 抽签结果。 */
export function fetchLotteryResults(
  query: LotteryResultQuery = {}
): Promise<EnrollmentPage<LotteryResultRecord>> {
  return request<unknown>({ url: '/enrollment/lottery-results', method: 'get', params: query }).then(
    (raw) => normalizeAnyPage(raw, normalizeLotteryResult)
  )
}

export interface LotteryRunResult {
  roundId: string
  drawBatchNo: string
  selectedCount: number
  waitlistCount: number
  invalidCount: number
  totalCount: number
  message: string
}

/** POST /enrollment/rounds/{id}/lottery 执行抽签开奖（幂等）。 */
export function runLottery(roundId: string): Promise<LotteryRunResult> {
  return request<unknown>({
    url: `/enrollment/rounds/${roundId}/lottery`,
    method: 'post'
  }).then((raw) => {
    const source = asRecord(raw)
    return {
      roundId: pickText(source, 'roundId') || roundId,
      drawBatchNo: pickText(source, 'drawBatchNo', 'batchNo'),
      selectedCount: pickNumber(source, 'selectedCount', 'selected'),
      waitlistCount: pickNumber(source, 'waitlistCount', 'waitCount'),
      invalidCount: pickNumber(source, 'invalidCount', 'invalid'),
      totalCount: pickNumber(source, 'totalCount', 'total'),
      message: pickText(source, 'message')
    }
  })
}

// ---------------------------------------------------------------------------
// 4. 课表（4）
// ---------------------------------------------------------------------------

export interface TimetableQuery {
  termId?: string
  weekNo?: number | string
}

export interface MajorTimetableQuery extends TimetableQuery {
  majorId?: string
  gradeYear?: string | number
}

export interface TimetableItem {
  classId: string
  classCode: string
  courseCode: string
  courseName: string
  teacher: string
  classroom: string
  timeSlot: string
  weekStart: number
  weekEnd: number
  weekPattern: string
  dayOfWeek: number
  sectionStart: number
  sectionEnd: number
}

export interface TimetableRecord {
  termId: string
  termName: string
  items: TimetableItem[]
}

function parseDayOfWeek(text: string): number {
  const direct = Number(text)
  if (Number.isFinite(direct) && direct >= 1 && direct <= 7) return direct
  if (/一|1/.test(text)) return 1
  if (/二|2/.test(text)) return 2
  if (/三|3/.test(text)) return 3
  if (/四|4/.test(text)) return 4
  if (/五|5/.test(text)) return 5
  if (/六|6/.test(text)) return 6
  if (/日|天|7/.test(text)) return 7
  return 0
}

function parseSections(text: string): [number, number] {
  const match = /(\d+)\s*(?:[-~,、至]\s*(\d+))?/.exec(text)
  if (!match) return [0, 0]
  const start = Number(match[1])
  const end = match[2] ? Number(match[2]) : start
  if (!Number.isFinite(start) || start <= 0) return [0, 0]
  return [start, end >= start ? end : start]
}

function normalizeTimetableItem(raw: RawRecord): TimetableItem {
  const timeSlot = pickText(raw, 'timeSlot', 'timeText', 'time', 'scheduleText')
  const dayFromField = pickNumber(raw, 'dayOfWeek', 'weekDay', 'day')
  const dayOfWeek = dayFromField || parseDayOfWeek(timeSlot)
  const sectionFrom = pickNumber(raw, 'sectionStart', 'startSection', 'sectionFrom')
  const sectionTo = pickNumber(raw, 'sectionEnd', 'endSection', 'sectionTo')
  const [parsedStart, parsedEnd] = parseSections(timeSlot)
  const sectionStart = sectionFrom || parsedStart
  const sectionEnd = sectionTo || sectionFrom || parsedEnd || sectionStart
  return {
    classId: pickText(raw, 'classId'),
    classCode: pickText(raw, 'classCode'),
    courseCode: pickText(raw, 'courseCode'),
    courseName: pickText(raw, 'courseName', 'course'),
    teacher: pickText(raw, 'teacher', 'teacherNames', 'teacherName'),
    classroom: pickText(raw, 'classroom', 'classroomName', 'room'),
    timeSlot,
    weekStart: pickNumber(raw, 'weekStart') || 1,
    weekEnd: pickNumber(raw, 'weekEnd') || 30,
    weekPattern: pickText(raw, 'weekPattern', 'pattern') || 'ALL',
    dayOfWeek,
    sectionStart,
    sectionEnd: sectionEnd || sectionStart
  }
}

function normalizeTimetable(raw: unknown): TimetableRecord {
  const source = asRecord(raw)
  const items = pickList(source, 'items', 'courses', 'timetable', 'records', 'classes').map((item) =>
    normalizeTimetableItem(asRecord(item))
  )
  return {
    termId: pickText(source, 'termId'),
    termName: pickText(source, 'termName'),
    items
  }
}

/** GET /enrollment/timetable 学期完整课表。 */
export function fetchTimetable(query: TimetableQuery = {}): Promise<TimetableRecord> {
  return request<unknown>({ url: '/enrollment/timetable', method: 'get', params: query }).then(
    normalizeTimetable
  )
}

/** GET /enrollment/timetable/week 周课表网格。 */
export function fetchWeekTimetable(query: TimetableQuery = {}): Promise<TimetableRecord> {
  return request<unknown>({ url: '/enrollment/timetable/week', method: 'get', params: query }).then(
    normalizeTimetable
  )
}

/** GET /enrollment/timetable/major 专业课表。 */
export function fetchMajorTimetable(query: MajorTimetableQuery = {}): Promise<TimetableRecord> {
  return request<unknown>({ url: '/enrollment/timetable/major', method: 'get', params: query }).then(
    normalizeTimetable
  )
}

/** GET /enrollment/timetable/export 导出课表 CSV（后端文件流）。 */
export function exportTimetable(query: TimetableQuery = {}): Promise<Blob> {
  return fetchBlob('/enrollment/timetable/export', { ...query })
}

// ---------------------------------------------------------------------------
// 5. 重修/刷分/补修/英语替换（7）
// ---------------------------------------------------------------------------

export interface RetakeQuery extends PageQuery {
  status?: string
  keyword?: string
}

export interface RetakeApplyRecord {
  id: string
  applyNo: string
  courseId: string
  courseCode: string
  courseName: string
  credit: string
  retakeType: string
  attemptNo: number
  originalScore: string
  feeAmount: string
  feeStatus: string
  status: string
  linkedSelectionId: string
  reason: string
  rejectReason: string
  createdAt: string
  auditTime: string
  studentNo: string
  studentName: string
}

export interface RetakeApplyInput {
  courseId: string
  retakeType: string
  originalGradeId?: string
  reason: string
}

export interface RetakeAuditInput {
  approved: boolean
  rejectReason?: string
  feeAmount?: string
}

export interface RetakeEligibleCourse {
  courseId: string
  courseCode: string
  courseName: string
  credit: string
  originalScore: string
  gradePoint: string
  originalGradeId: string
  attemptNo: number
  termName: string
  retakeTypes: string[]
}

export interface RetakeFeePreview {
  courseId: string
  courseName: string
  credit: string
  retakeType: string
  attemptNo: number
  unitPrice: string
  multiplier: string
  feeAmount: string
  description: string
}

function normalizeRetake(raw: RawRecord): RetakeApplyRecord {
  return {
    id: pickText(raw, 'id', 'applyId'),
    applyNo: pickText(raw, 'applyNo'),
    courseId: pickText(raw, 'courseId'),
    courseCode: pickText(raw, 'courseCode'),
    courseName: pickText(raw, 'courseName'),
    credit: pickText(raw, 'credit'),
    retakeType: pickText(raw, 'retakeType'),
    attemptNo: pickNumber(raw, 'attemptNo'),
    originalScore: pickText(raw, 'originalScore', 'score'),
    feeAmount: pickText(raw, 'feeAmount', 'fee'),
    feeStatus: pickText(raw, 'feeStatus'),
    status: pickText(raw, 'status'),
    linkedSelectionId: pickText(raw, 'linkedSelectionId'),
    reason: pickText(raw, 'reason', 'applyReason'),
    rejectReason: pickText(raw, 'rejectReason', 'auditRemark'),
    createdAt: pickText(raw, 'createdAt', 'createTime', 'applyTime'),
    auditTime: pickText(raw, 'auditTime'),
    studentNo: pickText(raw, 'studentNo'),
    studentName: pickText(raw, 'studentName', 'name')
  }
}

/** GET /enrollment/retake-applies 申请分页。 */
export function fetchRetakeApplies(query: RetakeQuery = {}): Promise<EnrollmentPage<RetakeApplyRecord>> {
  return request<unknown>({ url: '/enrollment/retake-applies', method: 'get', params: query }).then(
    (raw) => normalizeAnyPage(raw, normalizeRetake)
  )
}

/** GET /enrollment/retake-applies/{id} 申请详情（含费用计算）。 */
export function fetchRetakeApplyDetail(id: string): Promise<RetakeApplyRecord> {
  return request<unknown>({ url: `/enrollment/retake-applies/${id}`, method: 'get' }).then((raw) =>
    normalizeRetake(asRecord(raw))
  )
}

/** POST /enrollment/retake-applies 提交重修/刷分/补修/英语替换申请。 */
export function createRetakeApply(payload: RetakeApplyInput): Promise<RetakeApplyRecord> {
  return request<unknown>({
    url: '/enrollment/retake-applies',
    method: 'post',
    data: wire(payload)
  }).then((raw) => normalizeRetake(asRecord(raw)))
}

/** POST /enrollment/retake-applies/{id}/cancel 取消申请。 */
export function cancelRetakeApply(id: string): Promise<void> {
  return request<void>({ url: `/enrollment/retake-applies/${id}/cancel`, method: 'post' })
}

/** POST /enrollment/retake-applies/{id}/audit 教务审核（通过后生成选课/账单）。 */
export function auditRetakeApply(id: string, payload: RetakeAuditInput): Promise<void> {
  return request<void>({
    url: `/enrollment/retake-applies/${id}/audit`,
    method: 'post',
    data: wire(payload)
  })
}

function normalizeEligibleCourse(raw: RawRecord): RetakeEligibleCourse {
  const rawTypes = raw.retakeTypes
  const retakeTypes = Array.isArray(rawTypes)
    ? rawTypes.map((item) => String(item))
    : pickText(raw, 'retakeType')
      ? [pickText(raw, 'retakeType')]
      : []
  return {
    courseId: pickText(raw, 'courseId'),
    courseCode: pickText(raw, 'courseCode'),
    courseName: pickText(raw, 'courseName'),
    credit: pickText(raw, 'credit'),
    originalScore: pickText(raw, 'originalScore', 'score'),
    gradePoint: pickText(raw, 'gradePoint', 'gpa'),
    originalGradeId: pickText(raw, 'originalGradeId', 'gradeId'),
    attemptNo: pickNumber(raw, 'attemptNo'),
    termName: pickText(raw, 'termName'),
    retakeTypes
  }
}

/** GET /enrollment/retake-applies/eligible-courses 可重修/刷分课程。 */
export function fetchRetakeEligibleCourses(keyword?: string): Promise<RetakeEligibleCourse[]> {
  return request<unknown>({
    url: '/enrollment/retake-applies/eligible-courses',
    method: 'get',
    params: keyword ? { keyword } : undefined
  }).then((raw) => normalizeList(raw, normalizeEligibleCourse, 'courses'))
}

/** GET /enrollment/retake-applies/fee-preview 费用试算。 */
export function fetchRetakeFeePreview(params: {
  courseId: string
  retakeType: string
}): Promise<RetakeFeePreview> {
  return request<unknown>({
    url: '/enrollment/retake-applies/fee-preview',
    method: 'get',
    params
  }).then((raw) => {
    const source = asRecord(raw)
    return {
      courseId: pickText(source, 'courseId'),
      courseName: pickText(source, 'courseName'),
      credit: pickText(source, 'credit'),
      retakeType: pickText(source, 'retakeType'),
      attemptNo: pickNumber(source, 'attemptNo'),
      unitPrice: pickText(source, 'unitPrice', 'basePrice'),
      multiplier: pickText(source, 'multiplier', 'ratio'),
      feeAmount: pickText(source, 'feeAmount', 'fee'),
      description: pickText(source, 'description', 'formula', 'remark')
    }
  })
}

// ---------------------------------------------------------------------------
// 6. 学分收费与教材（10）
// ---------------------------------------------------------------------------

export interface FeeBillQuery extends PageQuery {
  termId?: string
  status?: string
  keyword?: string
}

export interface FeeBillItem {
  id: string
  itemName: string
  itemType: string
  amount: string
  quantity: string
  unitPrice: string
  courseName: string
  remark: string
}

export interface PaymentRecordItem {
  id: string
  amount: string
  paymentMethod: string
  transactionNo: string
  paidTime: string
  operatorName: string
}

export interface FeeBillRecord {
  id: string
  billNo: string
  billType: string
  termId: string
  termName: string
  studentId: string
  studentNo: string
  studentName: string
  className: string
  totalAmount: string
  paidAmount: string
  unpaidAmount: string
  status: string
  dueDate: string
  remark: string
  createdAt: string
  items: FeeBillItem[]
  paymentRecords: PaymentRecordItem[]
}

export interface FeeBillSummary {
  termId: string
  termName: string
  owes: boolean
  status: string
  totalAmount: string
  paidAmount: string
  unpaidAmount: string
  billCount: number
  dueDate: string
}

export interface PaymentRecordInput {
  amount: string
  paymentMethod: string
  transactionNo: string
  paidTime: string
}

function normalizeFeeBillItem(raw: RawRecord): FeeBillItem {
  return {
    id: pickText(raw, 'id'),
    itemName: pickText(raw, 'itemName', 'name'),
    itemType: pickText(raw, 'itemType', 'feeType', 'type'),
    amount: pickText(raw, 'amount'),
    quantity: pickText(raw, 'quantity'),
    unitPrice: pickText(raw, 'unitPrice', 'price'),
    courseName: pickText(raw, 'courseName'),
    remark: pickText(raw, 'remark')
  }
}

function normalizePaymentRecord(raw: RawRecord): PaymentRecordItem {
  return {
    id: pickText(raw, 'id'),
    amount: pickText(raw, 'amount'),
    paymentMethod: pickText(raw, 'paymentMethod'),
    transactionNo: pickText(raw, 'transactionNo'),
    paidTime: pickText(raw, 'paidTime', 'createdAt'),
    operatorName: pickText(raw, 'operatorName', 'operator')
  }
}

function normalizeFeeBill(raw: RawRecord): FeeBillRecord {
  const totalAmount = pickText(raw, 'totalAmount', 'amount')
  const paidAmount = pickText(raw, 'paidAmount', 'paid')
  const unpaidAmount = pickText(raw, 'unpaidAmount')
  return {
    id: pickText(raw, 'id', 'billId'),
    billNo: pickText(raw, 'billNo', 'billCode'),
    billType: pickText(raw, 'billType'),
    termId: pickText(raw, 'termId'),
    termName: pickText(raw, 'termName'),
    studentId: pickText(raw, 'studentId'),
    studentNo: pickText(raw, 'studentNo'),
    studentName: pickText(raw, 'studentName', 'name'),
    className: pickText(raw, 'className'),
    totalAmount,
    paidAmount,
    unpaidAmount:
      unpaidAmount ||
      (totalAmount && paidAmount ? String(Math.max(0, Number(totalAmount) - Number(paidAmount))) : totalAmount),
    status: pickText(raw, 'status'),
    dueDate: pickText(raw, 'dueDate', 'payDeadline'),
    remark: pickText(raw, 'remark'),
    createdAt: pickText(raw, 'createdAt', 'createTime'),
    items: pickList(raw, 'items', 'billItems', 'details').map((item) =>
      normalizeFeeBillItem(asRecord(item))
    ),
    paymentRecords: pickList(raw, 'paymentRecords', 'payments', 'records').map((item) =>
      normalizePaymentRecord(asRecord(item))
    )
  }
}

/** GET /enrollment/fee-bills 账单分页（学生本人 / 教务全量）。 */
export function fetchFeeBills(query: FeeBillQuery = {}): Promise<EnrollmentPage<FeeBillRecord>> {
  return request<unknown>({ url: '/enrollment/fee-bills', method: 'get', params: query }).then((raw) =>
    normalizeAnyPage(raw, normalizeFeeBill)
  )
}

/** GET /enrollment/fee-bills/{id} 账单详情。 */
export function fetchFeeBillDetail(id: string): Promise<FeeBillRecord> {
  return request<unknown>({ url: `/enrollment/fee-bills/${id}`, method: 'get' }).then((raw) =>
    normalizeFeeBill(asRecord(raw))
  )
}

/** GET /enrollment/fee-bills/summary 欠费状态与总额。 */
export function fetchFeeBillSummary(termId?: string): Promise<FeeBillSummary> {
  return request<unknown>({
    url: '/enrollment/fee-bills/summary',
    method: 'get',
    params: termId ? { termId } : undefined
  }).then((raw) => {
    const source = asRecord(raw)
    const totalAmount = pickText(source, 'totalAmount', 'total')
    const paidAmount = pickText(source, 'paidAmount', 'paid')
    const unpaid = pickText(source, 'unpaidAmount', 'unpaid', 'arrears')
    const unpaidAmount =
      unpaid || (totalAmount ? String(Math.max(0, Number(totalAmount) - Number(paidAmount || 0))) : '0')
    return {
      termId: pickText(source, 'termId'),
      termName: pickText(source, 'termName'),
      owes: pickBool(source, 'owes', 'hasArrears', 'overdue') || Number(unpaidAmount) > 0,
      status: pickText(source, 'status', 'payStatus'),
      totalAmount,
      paidAmount,
      unpaidAmount,
      billCount: pickNumber(source, 'billCount', 'count'),
      dueDate: pickText(source, 'dueDate', 'payDeadline')
    }
  })
}

/** GET /enrollment/fee-bills/{id}/items 账单明细。 */
export function fetchFeeBillItems(id: string): Promise<FeeBillItem[]> {
  return request<unknown>({ url: `/enrollment/fee-bills/${id}/items`, method: 'get' }).then((raw) =>
    normalizeList(raw, normalizeFeeBillItem, 'items')
  )
}

/** GET /enrollment/fee-bills/export 导出缴费明细 CSV（后端文件流）。 */
export function exportFeeBills(query: Omit<FeeBillQuery, 'pageNum' | 'pageSize'> = {}): Promise<Blob> {
  return fetchBlob('/enrollment/fee-bills/export', { ...query })
}

/** POST /enrollment/fee-bills/{id}/payment-records 登记缴费（财务/教务）。 */
export function createPaymentRecord(
  billId: string,
  payload: PaymentRecordInput
): Promise<PaymentRecordItem> {
  return request<unknown>({
    url: `/enrollment/fee-bills/${billId}/payment-records`,
    method: 'post',
    data: wire(payload)
  }).then((raw) => normalizePaymentRecord(asRecord(raw)))
}

export interface TextbookOrderQuery extends PageQuery {
  termId?: string
  status?: string
}

export interface TextbookOrderItem {
  id: string
  classId: string
  classCode: string
  courseName: string
  textbookId: string
  textbookName: string
  textbookCode: string
  quantity: number
  unitPrice: string
  discountPrice: string
  amount: string
}

export interface TextbookOrderRecord {
  id: string
  orderNo: string
  termId: string
  termName: string
  studentId: string
  studentNo: string
  studentName: string
  className: string
  totalAmount: string
  status: string
  remark: string
  createdAt: string
  items: TextbookOrderItem[]
}

export interface TextbookOrderInput {
  termId: string
  items: Array<{ classId: string; textbookId: string; quantity: number }>
}

export interface TextbookStatusInput {
  status: 'CONFIRMED' | 'PICKED'
}

function normalizeTextbookOrderItem(raw: RawRecord): TextbookOrderItem {
  return {
    id: pickText(raw, 'id'),
    classId: pickText(raw, 'classId'),
    classCode: pickText(raw, 'classCode'),
    courseName: pickText(raw, 'courseName'),
    textbookId: pickText(raw, 'textbookId'),
    textbookName: pickText(raw, 'textbookName', 'name'),
    textbookCode: pickText(raw, 'textbookCode', 'isbn'),
    quantity: pickNumber(raw, 'quantity') || 1,
    unitPrice: pickText(raw, 'unitPrice', 'price'),
    discountPrice: pickText(raw, 'discountPrice'),
    amount: pickText(raw, 'amount', 'totalAmount')
  }
}

function normalizeTextbookOrder(raw: RawRecord): TextbookOrderRecord {
  return {
    id: pickText(raw, 'id', 'orderId'),
    orderNo: pickText(raw, 'orderNo', 'orderCode'),
    termId: pickText(raw, 'termId'),
    termName: pickText(raw, 'termName'),
    studentId: pickText(raw, 'studentId'),
    studentNo: pickText(raw, 'studentNo'),
    studentName: pickText(raw, 'studentName', 'name'),
    className: pickText(raw, 'className'),
    totalAmount: pickText(raw, 'totalAmount', 'amount'),
    status: pickText(raw, 'status'),
    remark: pickText(raw, 'remark'),
    createdAt: pickText(raw, 'createdAt', 'createTime'),
    items: pickList(raw, 'items', 'orderItems', 'details').map((item) =>
      normalizeTextbookOrderItem(asRecord(item))
    )
  }
}

/** GET /enrollment/textbook-orders 我的/全部教材订购分页。 */
export function fetchTextbookOrders(
  query: TextbookOrderQuery = {}
): Promise<EnrollmentPage<TextbookOrderRecord>> {
  return request<unknown>({ url: '/enrollment/textbook-orders', method: 'get', params: query }).then(
    (raw) => normalizeAnyPage(raw, normalizeTextbookOrder)
  )
}

/** POST /enrollment/textbook-orders 教材下单。 */
export function createTextbookOrder(payload: TextbookOrderInput): Promise<TextbookOrderRecord> {
  return request<unknown>({
    url: '/enrollment/textbook-orders',
    method: 'post',
    data: wire(payload)
  }).then((raw) => normalizeTextbookOrder(asRecord(raw)))
}

/** POST /enrollment/textbook-orders/{id}/cancel 取消订购（未确认前）。 */
export function cancelTextbookOrder(id: string): Promise<void> {
  return request<void>({ url: `/enrollment/textbook-orders/${id}/cancel`, method: 'post' })
}

/** PUT /enrollment/textbook-orders/{id}/status 教务确认/领取。 */
export function updateTextbookOrderStatus(
  id: string,
  status: TextbookStatusInput['status']
): Promise<void> {
  return request<void>({
    url: `/enrollment/textbook-orders/${id}/status`,
    method: 'put',
    data: wire({ status })
  })
}