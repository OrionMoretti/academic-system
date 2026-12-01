import { request } from './http'

/** 后端统一分页结构（Long 序列化为字符串） */
export interface PageResult<T> {
  records: T[]
  total: string | number
  pageNum: string | number
  pageSize: string | number
}

export interface SystemUser {
  id: number
  username: string
  realName: string
  userType: string
  deptId: number | null
  deptName: string | null
  phone: string | null
  email: string | null
  gender: number | null
  status: number | null
  remark: string | null
  roleIds: number[]
  roleNames: string[]
  createTime: string | null
}

export interface SystemRole {
  id: number
  roleCode: string
  roleName: string
  dataScope: string
  isBuiltin: number
  sortNo: number
  status: number
  remark: string | null
  menuIds: number[]
  deptIds: number[]
  createTime: string | null
}

export interface SystemMenu {
  id: number
  parentId: number
  menuName: string
  menuType: 'DIR' | 'MENU' | 'BUTTON' | string
  path: string | null
  component: string | null
  queryParam: string | null
  perm: string | null
  icon: string | null
  sortNo: number
  visible: number
  keepAlive: number
  status: number
  remark: string | null
  children: SystemMenu[]
}

export interface DictType {
  id: number
  dictCode: string
  dictName: string
  status: number
  remark: string | null
  createTime: string | null
}

export interface DictData {
  id: number
  dictTypeId: number
  dictLabel: string
  dictValue: string
  dictSort: number
  cssClass: string | null
  isDefault: number
  status: number
  remark: string | null
}

export interface RuleConfig {
  id: number
  ruleGroup: string
  configKey: string
  configName: string
  configValue: string
  valueType: string
  unit: string | null
  effectiveTermId: number | null
  effectiveDate: string | null
  version: number
  editable: number
  status: number
  remark: string | null
  updateTime: string | null
}

export interface RuleConfigLog {
  id: number
  configId: number
  configKey: string
  oldValue: string
  newValue: string
  changeReason: string
  operatorId: number | null
  operateTime: string
}

export interface OperLog {
  id: number
  title: string
  businessType: string
  method: string
  requestMethod: string
  operUserId: number | null
  operName: string | null
  deptName: string | null
  operUrl: string
  operIp: string | null
  operLocation: string | null
  operParam: string | null
  jsonResult: string | null
  status: number
  errorMsg: string | null
  costTime: number
  operTime: string
}

export interface LoginLog {
  id: number
  username: string
  ip: string | null
  location: string | null
  browser: string | null
  os: string | null
  status: number
  msg: string | null
  loginTime: string
}

type Query = Record<string, unknown>

/** 用户管理 */
export const userApi = {
  page: (params: Query) => request<PageResult<SystemUser>>({ url: '/system/users/page', params }),
  detail: (id: number) => request<SystemUser>({ url: `/system/users/${id}` }),
  create: (data: Query) => request<number>({ url: '/system/users', method: 'post', data }),
  update: (id: number, data: Query) => request<void>({ url: `/system/users/${id}`, method: 'put', data }),
  remove: (id: number) => request<void>({ url: `/system/users/${id}`, method: 'delete' }),
  status: (id: number, status: number) =>
    request<void>({ url: `/system/users/${id}/status`, method: 'put', params: { status } }),
  resetPassword: (id: number) => request<void>({ url: `/system/users/${id}/reset-password`, method: 'put' }),
  roles: (id: number, roleIds: number[]) =>
    request<void>({ url: `/system/users/${id}/roles`, method: 'put', data: roleIds })
}

/** 角色管理 */
export const roleApi = {
  page: (params: Query) => request<PageResult<SystemRole>>({ url: '/system/roles/page', params }),
  options: () => request<SystemRole[]>({ url: '/system/roles/options' }),
  detail: (id: number) => request<SystemRole>({ url: `/system/roles/${id}` }),
  create: (data: Query) => request<number>({ url: '/system/roles', method: 'post', data }),
  update: (id: number, data: Query) => request<void>({ url: `/system/roles/${id}`, method: 'put', data }),
  remove: (id: number) => request<void>({ url: `/system/roles/${id}`, method: 'delete' }),
  menus: (id: number, menuIds: number[]) =>
    request<void>({ url: `/system/roles/${id}/menus`, method: 'put', data: menuIds }),
  depts: (id: number, deptIds: number[]) =>
    request<void>({ url: `/system/roles/${id}/depts`, method: 'put', data: deptIds })
}

/** 菜单管理 */
export const menuApi = {
  tree: () => request<SystemMenu[]>({ url: '/system/menus/tree' }),
  current: () => request<SystemMenu[]>({ url: '/system/menus/current' }),
  detail: (id: number) => request<SystemMenu>({ url: `/system/menus/${id}` }),
  create: (data: Query) => request<number>({ url: '/system/menus', method: 'post', data }),
  update: (id: number, data: Query) => request<void>({ url: `/system/menus/${id}`, method: 'put', data }),
  remove: (id: number) => request<void>({ url: `/system/menus/${id}`, method: 'delete' })
}

/** 数据字典 */
export const dictApi = {
  typePage: (params: Query) => request<PageResult<DictType>>({ url: '/system/dicts/types/page', params }),
  typeList: () => request<DictType[]>({ url: '/system/dicts/types' }),
  createType: (data: Query) => request<number>({ url: '/system/dicts/types', method: 'post', data }),
  updateType: (id: number, data: Query) =>
    request<void>({ url: `/system/dicts/types/${id}`, method: 'put', data }),
  removeType: (id: number) => request<void>({ url: `/system/dicts/types/${id}`, method: 'delete' }),
  dataPage: (params: Query) => request<PageResult<DictData>>({ url: '/system/dicts/data/page', params }),
  createData: (data: Query) => request<number>({ url: '/system/dicts/data', method: 'post', data }),
  updateData: (id: number, data: Query) =>
    request<void>({ url: `/system/dicts/data/${id}`, method: 'put', data }),
  removeData: (id: number) => request<void>({ url: `/system/dicts/data/${id}`, method: 'delete' }),
  byCode: (dictCode: string) => request<DictData[]>({ url: `/system/dicts/data/by-code/${dictCode}` })
}

/** 规则参数（改配置不改代码） */
export const ruleApi = {
  groups: () => request<string[]>({ url: '/system/rule-configs/groups' }),
  page: (params: Query) => request<PageResult<RuleConfig>>({ url: '/system/rule-configs/page', params }),
  update: (id: number, data: Query) =>
    request<void>({ url: `/system/rule-configs/${id}`, method: 'put', data }),
  history: (id: number) => request<RuleConfigLog[]>({ url: `/system/rule-configs/${id}/history` })
}

/** 操作日志 / 登录日志 */
export const logApi = {
  operPage: (params: Query) => request<PageResult<OperLog>>({ url: '/system/logs/oper/page', params }),
  operDetail: (id: number) => request<OperLog>({ url: `/system/logs/oper/${id}` }),
  loginPage: (params: Query) => request<PageResult<LoginLog>>({ url: '/system/logs/login/page', params })
}