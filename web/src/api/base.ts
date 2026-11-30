/**
 * 模块 2「基础数据与教学计划」——基础数据接口封装。
 *
 * 后端约定（jwc-academic / BaseDataController）：
 * - 通用资源 CRUD：/api/base/{resource}，resource 为 depts/majors/... 等小写复数；
 * - 分页返回 Result<PageResult<T>>，http.ts 已解包 Result，PageResult 的
 *   total/pageNum/pageSize 为 Long，经 JacksonConfig 序列化为字符串；
 * - 所有 ID、BigDecimal（学分等）在响应中均为字符串，前端一律按 string 保存；
 * - 请求体中 Long/Integer 字段需要发 JSON 数字（后端用 ((Number) v).longValue()）。
 */
import { request } from './http'

/** 分页结果（与后端 com.fdzcxy.jwc.common.api.PageResult 对齐）。 */
export interface PageResult<T> {
  records: T[]
  total: string
  pageNum: string
  pageSize: string
}

/** 通用资源行，字段名与后端实体 camelCase 属性一致。 */
export interface BaseRecord {
  id?: string
  status?: number
  children?: BaseRecord[]
  [key: string]: unknown
}

/** 通用查询参数（pageNum/pageSize/keyword + 任意实体字段等值筛选）。 */
export interface BaseQuery {
  pageNum?: number
  pageSize?: number
  keyword?: string
  status?: number | string
  [key: string]: unknown
}

/** 下拉选项来源类型（对应 /api/base/options/{type}，首字母小写）。 */
export type BaseOptionType =
  | 'dept'
  | 'major'
  | 'direction'
  | 'grade'
  | 'class'
  | 'term'
  | 'category'
  | 'course'
  | 'building'
  | 'classroom'
  | 'teacher'

/** 下拉选项：后端统一返回 { id, name, code }，id 为字符串。 */
export interface BaseOption {
  id: string
  name: string
  code?: string
}

/** 仅 depts / categories 支持树形接口。 */
export type TreeResource = 'depts' | 'categories'

/** 分页查询任意基础数据资源。 */
export function fetchBasePage<T extends BaseRecord = BaseRecord>(
  resource: string,
  params: BaseQuery = {}
): Promise<PageResult<T>> {
  return request<PageResult<T>>({ url: `/base/${resource}`, method: 'get', params })
}

/**
 * 一次性拉取资源全部数据（自动翻页，单页最大 100 条）。
 * 仅用于校历、方向等小数据量场景，避免页面写循环分页逻辑。
 */
export async function fetchBaseAll<T extends BaseRecord = BaseRecord>(
  resource: string,
  params: BaseQuery = {}
): Promise<T[]> {
  const pageSize = 100
  const rows: T[] = []
  let pageNum = 1
  let total = Number.POSITIVE_INFINITY
  while (rows.length < total && pageNum <= 20) {
    const page = await fetchBasePage<T>(resource, { ...params, pageNum, pageSize })
    rows.push(...page.records)
    total = Number(page.total ?? 0)
    if (page.records.length === 0) break
    pageNum += 1
  }
  return rows
}

/** 查询单条记录。 */
export function fetchBaseDetail<T extends BaseRecord = BaseRecord>(
  resource: string,
  id: string
): Promise<T> {
  return request<T>({ url: `/base/${resource}/${id}`, method: 'get' })
}

/** 新增记录。 */
export function createBaseRecord(
  resource: string,
  payload: Record<string, unknown>
): Promise<BaseRecord> {
  return request<BaseRecord>({ url: `/base/${resource}`, method: 'post', data: payload })
}

/** 修改记录（后端为部分更新，仅提交需要变更的字段即可）。 */
export function updateBaseRecord(
  resource: string,
  id: string,
  payload: Record<string, unknown>
): Promise<BaseRecord> {
  return request<BaseRecord>({ url: `/base/${resource}/${id}`, method: 'put', data: payload })
}

/** 删除记录。 */
export function deleteBaseRecord(resource: string, id: string): Promise<void> {
  return request<void>({ url: `/base/${resource}/${id}`, method: 'delete' })
}

/** 院系 / 课程类别树形结构。 */
export function fetchBaseTree(resource: TreeResource): Promise<BaseRecord[]> {
  return request<BaseRecord[]>({ url: `/base/${resource}/tree`, method: 'get' })
}

/** 通用下拉选项。 */
export function fetchOptions(type: BaseOptionType): Promise<BaseOption[]> {
  return request<BaseOption[]>({ url: `/base/options/${type}`, method: 'get' })
}

/** 当前学期（/api/base/terms/current）。 */
export interface CurrentTerm {
  id: string
  termCode: string
  academicYear: string
  termNo: string
  startDate: string
  endDate: string
  teachingWeeks?: string
}

/** 查询当前学期。 */
export function fetchCurrentTerm(): Promise<CurrentTerm> {
  return request<CurrentTerm>({ url: '/base/terms/current', method: 'get' })
}

/** 将指定学期设为当前学期。 */
export function markCurrentTerm(termId: string): Promise<void> {
  return request<void>({ url: `/base/terms/${termId}/current`, method: 'put' })
}

/** 校历单日记录（GET /api/base/calendars）。 */
export interface CalendarDay {
  id?: string
  termId?: string
  calendarDate: string
  weekNo: number | string
  weekday: number | string
  dayType: string
  remark?: string
}

/** 生成某学期校历（会先删除该学期旧校历后重建）。 */
export function generateCalendar(termId: string): Promise<{ termId: string; days: string | number }> {
  return request<{ termId: string; days: string | number }>({
    url: '/base/calendars/generate',
    method: 'post',
    data: { termId: Number(termId) }
  })
}

/** 修改某学期某一天的校历类型 / 备注。 */
export function updateCalendarDay(
  calendarDate: string,
  payload: { termId: number; dayType: string; remark?: string }
): Promise<void> {
  return request<void>({
    url: `/base/calendars/${encodeURIComponent(calendarDate)}`,
    method: 'put',
    data: payload
  })
}