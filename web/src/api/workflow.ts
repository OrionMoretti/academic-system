import { request } from './http'

/** 统一分页返回。 */
export interface PageResult<T> {
  records: T[]
  total: number
  pageNum: number
  pageSize: number
}

export interface WorkflowTask {
  taskId: string
  instanceId: string
  nodeCode: string
  nodeOrder: number
  instanceNo: string
  title: string
  businessType: string
  applicantId: string
  instanceStatus: string
  submitTime: string
  deadlineTime?: string
}

export interface WorkflowDefinition {
  nodes?: WorkflowNode[]
  id: string
  flowCode: string
  flowName: string
  businessType: string
  versionNo?: number
  status: number
  nodeCount?: number
  updateTime?: string
}

export interface WorkflowInstance {
  id: string
  instanceNo: string
  businessType: string
  title: string
  applicantId: string
  applicantName?: string
  status: string
  submitTime: string
  finishTime?: string
  currentNodeCode?: string
}

export interface ApplicationType {
  type: string
  name: string
}

export interface ApplicationRecord {
  id: string
  applyNo: string
  type?: string
  typeName?: string
  studentId?: string
  status: string
  applyTime: string
  wfInstanceId?: string
  reason?: string
  [key: string]: unknown
}

/** 待办。 */
export function fetchTodoTasks(businessType?: string): Promise<WorkflowTask[]> {
  return request({ url: '/workflow/tasks/todo', method: 'get', params: { businessType } })
}

/** 已办。 */
export function fetchDoneTasks(limit = 100): Promise<WorkflowTask[]> {
  return request({ url: '/workflow/tasks/done', method: 'get', params: { limit } })
}

/** 流程定义。 */
export function fetchDefinitions(params?: Record<string, unknown>): Promise<PageResult<WorkflowDefinition>> {
  return request({ url: '/workflow/definitions', method: 'get', params })
}

export interface WorkflowNode {
  id: string
  nodeCode: string
  nodeName: string
  nodeOrder: number
  nodeType: string
  approverType: string
  approverValue: string
}

/** 流程定义详情（含节点）。 */
export function fetchDefinitionDetail(id: string): Promise<WorkflowDefinition> {
  return request({ url: `/workflow/definitions/${id}`, method: 'get' })
}

/** 发布流程定义。 */
export function publishDefinition(id: string): Promise<void> {
  return request({ url: `/workflow/definitions/${id}/publish`, method: 'post' })
}

/** 审批通过。 */
export function approveTask(id: string, comment: string): Promise<Record<string, unknown>> {
  return request({ url: `/workflow/tasks/${id}/approve`, method: 'post', data: { comment } })
}

/** 审批驳回。 */
export function rejectTask(id: string, comment: string): Promise<Record<string, unknown>> {
  return request({ url: `/workflow/tasks/${id}/reject`, method: 'post', data: { comment } })
}

/** 实例台账。 */
export function fetchInstances(params?: Record<string, unknown>): Promise<PageResult<WorkflowInstance>> {
  return request({ url: '/workflow/instances', method: 'get', params })
}

/** 实例详情。 */
export function fetchInstanceDetail(id: string): Promise<Record<string, unknown>> {
  return request({ url: `/workflow/instances/${id}`, method: 'get' })
}

/** 实例记录。 */
export function fetchInstanceRecords(id: string): Promise<Record<string, unknown>[]> {
  return request({ url: `/workflow/instances/${id}/records`, method: 'get' })
}

/** 催办。 */
export function urgeInstance(id: string, content: string): Promise<void> {
  return request({ url: `/workflow/instances/${id}/urge`, method: 'post', data: { content } })
}

/** 可申请类型。 */
export function fetchApplicationTypes(): Promise<ApplicationType[]> {
  return request({ url: '/applications/types', method: 'get' })
}

/** 我的申请。 */
export function fetchMyApplications(limit = 100): Promise<ApplicationRecord[]> {
  return request({ url: '/applications/my', method: 'get', params: { limit } })
}

/** 提交申请。 */
export function submitApplication(type: string, data: Record<string, unknown>): Promise<Record<string, unknown>> {
  return request({ url: `/applications/${type}`, method: 'post', data })
}

/** 撤回申请。 */
export function withdrawApplication(type: string, id: string): Promise<void> {
  return request({ url: `/applications/${type}/${id}/withdraw`, method: 'post' })
}

/** 取消申请。 */
export function cancelApplication(type: string, id: string): Promise<void> {
  return request({ url: `/applications/${type}/${id}/cancel`, method: 'post' })
}

/** 申请分页（管理端）。 */
export function fetchApplicationPage(
  type: string,
  params?: Record<string, unknown>
): Promise<PageResult<ApplicationRecord>> {
  return request({ url: `/applications/${type}`, method: 'get', params })
}

/** 申请详情。 */
export function fetchApplicationDetail(type: string, id: string): Promise<Record<string, unknown>> {
  return request({ url: `/applications/${type}/${id}`, method: 'get' })
}

/** 申请统计。 */
export function fetchApplicationStatistics(): Promise<Record<string, unknown>> {
  return request({ url: '/applications/statistics', method: 'get' })
}