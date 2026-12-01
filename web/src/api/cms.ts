import { request } from './http'

export interface PageResult<T> {
  records: T[]
  total: string | number
  pageNum: string | number
  pageSize: string | number
}

export interface Notice {
  id: string
  title: string
  noticeType: string
  summary?: string
  content?: string
  publisherId?: string
  publisherName?: string
  publishTime?: string
  expireTime?: string
  targetType?: string
  targetId?: string
  topFlag?: number
  status?: string
  attachmentFileId?: string
  remark?: string
  readFlag?: boolean
  readCount?: string | number
}

export interface Guide {
  id: string
  title: string
  category?: string
  content: string
  sortNo?: number
  status?: number
  publisherId?: string
  publisherName?: string
  publishTime?: string
  remark?: string
}

export interface Contact {
  id: string
  deptId?: string
  deptName?: string
  contactName: string
  duty?: string
  phone?: string
  officeRoom?: string
  email?: string
  sortNo?: number
  status?: number
  remark?: string
}

export interface Message {
  id: string
  rootId: string
  parentId: string
  senderId: string
  senderName?: string
  receiverId: string
  receiverName?: string
  title?: string
  content: string
  messageType?: string
  isRead?: number
  status?: string
  createTime?: string
}

export interface MessageThread {
  root: Message
  replies: Message[]
  status: string
  counterpartName?: string
}

export interface Responder {
  userId: string
  username: string
  realName: string
  userType?: string
  roleNames?: string
  deptName?: string
}

export interface NoticeSave {
  title: string
  noticeType: string
  summary?: string
  content: string
  targetType: string
  targetId?: string | number | null
  topFlag: number
  expireTime?: string | null
  publishNow: boolean
  remark?: string
}

export interface GuideSave {
  title: string
  category?: string
  content: string
  sortNo: number
  status: number
  remark?: string
}

export interface ContactSave {
  deptId?: string | number | null
  contactName: string
  duty?: string
  phone?: string
  officeRoom?: string
  email?: string
  sortNo: number
  status: number
  remark?: string
}

/* ---------------- 师生端 ---------------- */

export function portalNotices(params: { noticeType?: string; pageNum?: number; pageSize?: number }) {
  return request<PageResult<Notice>>({ url: '/portal/notices', method: 'get', params })
}
export function portalImportantNotices() {
  return request<Notice[]>({ url: '/portal/notices/important', method: 'get' })
}
export function portalUnreadCount() {
  return request<number>({ url: '/portal/notices/unread-count', method: 'get' })
}
export function portalNoticeDetail(id: string) {
  return request<Notice>({ url: `/portal/notices/${id}`, method: 'get' })
}
export function portalGuides(params: { category?: string; keyword?: string } = {}) {
  return request<Guide[]>({ url: '/portal/guides', method: 'get', params })
}
export function portalGuideDetail(id: string) {
  return request<Guide>({ url: `/portal/guides/${id}`, method: 'get' })
}
export function portalContacts(deptId?: string) {
  return request<Contact[]>({ url: '/portal/contacts', method: 'get', params: { deptId } })
}
export function portalResponders() {
  return request<Responder[]>({ url: '/portal/messages/responders', method: 'get' })
}
export function portalMessages(params: { status?: string; pageNum?: number; pageSize?: number }) {
  return request<PageResult<Message>>({ url: '/portal/messages', method: 'get', params })
}
export function portalThread(rootId: string) {
  return request<MessageThread>({ url: `/portal/messages/${rootId}/thread`, method: 'get' })
}
export function createMessage(data: { title: string; content: string; receiverId: string }) {
  return request<string>({ url: '/portal/messages', method: 'post', data })
}
export function replyMessage(rootId: string, content: string) {
  return request<string>({ url: `/portal/messages/${rootId}/reply`, method: 'post', data: { content } })
}
export function closeMessage(rootId: string) {
  return request<void>({ url: `/portal/messages/${rootId}/close`, method: 'put' })
}

/* ---------------- 管理端 ---------------- */

export function adminNotices(params: {
  keyword?: string
  noticeType?: string
  status?: string
  pageNum?: number
  pageSize?: number
}) {
  return request<PageResult<Notice>>({ url: '/cms/notices', method: 'get', params })
}
export function adminNoticeDetail(id: string) {
  return request<Notice>({ url: `/cms/notices/${id}`, method: 'get' })
}
export function createNotice(data: NoticeSave) {
  return request<string>({ url: '/cms/notices', method: 'post', data })
}
export function updateNotice(id: string, data: NoticeSave) {
  return request<void>({ url: `/cms/notices/${id}`, method: 'put', data })
}
export function deleteNotice(id: string) {
  return request<void>({ url: `/cms/notices/${id}`, method: 'delete' })
}
export function publishNotice(id: string) {
  return request<void>({ url: `/cms/notices/${id}/publish`, method: 'post' })
}
export function closeNotice(id: string) {
  return request<void>({ url: `/cms/notices/${id}/close`, method: 'post' })
}

export function adminGuides(params: {
  keyword?: string
  category?: string
  pageNum?: number
  pageSize?: number
}) {
  return request<PageResult<Guide>>({ url: '/cms/guides', method: 'get', params })
}
export function createGuide(data: GuideSave) {
  return request<string>({ url: '/cms/guides', method: 'post', data })
}
export function updateGuide(id: string, data: GuideSave) {
  return request<void>({ url: `/cms/guides/${id}`, method: 'put', data })
}
export function deleteGuide(id: string) {
  return request<void>({ url: `/cms/guides/${id}`, method: 'delete' })
}

export function adminContacts(params: {
  keyword?: string
  deptId?: string
  pageNum?: number
  pageSize?: number
}) {
  return request<PageResult<Contact>>({ url: '/cms/contacts', method: 'get', params })
}
export function createContact(data: ContactSave) {
  return request<string>({ url: '/cms/contacts', method: 'post', data })
}
export function updateContact(id: string, data: ContactSave) {
  return request<void>({ url: `/cms/contacts/${id}`, method: 'put', data })
}
export function deleteContact(id: string) {
  return request<void>({ url: `/cms/contacts/${id}`, method: 'delete' })
}

export function adminMessages(params: {
  keyword?: string
  status?: string
  isRead?: number | string
  pageNum?: number
  pageSize?: number
}) {
  return request<PageResult<Message>>({ url: '/cms/messages', method: 'get', params })
}
export function adminThread(rootId: string) {
  return request<MessageThread>({ url: `/cms/messages/${rootId}/thread`, method: 'get' })
}
export function adminReply(rootId: string, content: string) {
  return request<string>({ url: `/cms/messages/${rootId}/reply`, method: 'post', data: { content } })
}
export function adminCloseMessage(rootId: string) {
  return request<void>({ url: `/cms/messages/${rootId}/close`, method: 'put' })
}