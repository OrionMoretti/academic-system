import { request } from './http'

/** 后端 PageResult 的字段；Long 统一被序列化为字符串。 */
export interface RagPageResult<T> {
  records: T[]
  total: string | number
  pageNum: string | number
  pageSize: string | number
}

export interface RagCitation {
  documentId: string
  title: string
  chunkId: string
  chunkNo: number
  score: string | number
  snippet: string
}

export interface RagChatResult {
  conversationId: string
  messageId: string
  answer: string
  citations: RagCitation[]
  model: string | null
  latencyMs: number
  fallback: boolean
  status: 'SUCCESS' | 'FALLBACK' | 'NO_CONTEXT'
}

export interface RagConversation {
  id: string
  title: string
  messageCount: number
  lastMessageTime: string | null
  createTime: string | null
}

export interface RagMessage {
  id: string
  role: 'USER' | 'ASSISTANT'
  content: string
  citations: RagCitation[]
  model: string | null
  latencyMs: number | null
  status: string
  createTime: string | null
}

export interface RagStatus {
  ragEnabled: boolean
  llmEnabled: boolean
  model: string | null
  documentCount: string | number
  chunkCount: string | number
  topK: number
}

export interface RagDocument {
  id: string
  title: string
  docType: string
  sourceType: string
  sourceId: string | null
  visibility: string
  deptId: string | null
  summary: string | null
  status: string
  chunkCount: number
  version: number
  updateTime: string | null
}

export interface RagDocumentDetail extends RagDocument {
  content: string
}

export interface RagChunk {
  id: string
  chunkNo: number
  content: string
  charCount: number
}

export interface RagDocumentForm {
  title: string
  docType: string
  visibility: string
  deptId?: string | null
  summary?: string
  content: string
  status: string
}

export interface RagUploadForm {
  file: File
  title?: string
  docType?: string
  visibility?: string
  deptId?: string
  summary?: string
}

/** 师生端问答。 */
export const ragApi = {
  chat(payload: { question: string; conversationId?: string | null }) {
    return request<RagChatResult>({ url: '/rag/chat', method: 'post', data: payload })
  },
  conversations() {
    return request<RagConversation[]>({ url: '/rag/conversations', method: 'get' })
  },
  messages(conversationId: string) {
    return request<RagMessage[]>({ url: `/rag/conversations/${conversationId}/messages`, method: 'get' })
  },
  feedback(messageId: string, rating: 'USEFUL' | 'NOT_USEFUL', comment?: string) {
    return request<void>({ url: `/rag/messages/${messageId}/feedback`, method: 'post', data: { rating, comment } })
  },
  deleteConversation(conversationId: string) {
    return request<void>({ url: `/rag/conversations/${conversationId}`, method: 'delete' })
  },
  status() {
    return request<RagStatus>({ url: '/rag/status', method: 'get' })
  }
}

/** 管理端知识库。 */
export const ragAdminApi = {
  page(params: { keyword?: string; docType?: string; status?: string; pageNum?: number; pageSize?: number }) {
    return request<RagPageResult<RagDocument>>({ url: '/rag/admin/documents', method: 'get', params })
  },
  detail(id: string) {
    return request<RagDocumentDetail>({ url: `/rag/admin/documents/${id}`, method: 'get' })
  },
  create(data: RagDocumentForm) {
    return request<string>({ url: '/rag/admin/documents', method: 'post', data })
  },
  update(id: string, data: RagDocumentForm) {
    return request<void>({ url: `/rag/admin/documents/${id}`, method: 'put', data })
  },
  remove(id: string) {
    return request<void>({ url: `/rag/admin/documents/${id}`, method: 'delete' })
  },
  upload(data: RagUploadForm) {
    const form = new FormData()
    form.append('file', data.file)
    if (data.title) form.append('title', data.title)
    if (data.docType) form.append('docType', data.docType)
    if (data.visibility) form.append('visibility', data.visibility)
    if (data.deptId) form.append('deptId', data.deptId)
    if (data.summary) form.append('summary', data.summary)
    return request<string>({
      url: '/rag/admin/documents/upload',
      method: 'post',
      data: form,
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  publish(id: string) {
    return request<void>({ url: `/rag/admin/documents/${id}/publish`, method: 'post' })
  },
  offline(id: string) {
    return request<void>({ url: `/rag/admin/documents/${id}/offline`, method: 'post' })
  },
  chunks(id: string) {
    return request<RagChunk[]>({ url: `/rag/admin/documents/${id}/chunks`, method: 'get' })
  },
  reindexAll() {
    return request<number>({ url: '/rag/admin/reindex-all', method: 'post' })
  },
  syncCms() {
    return request<number>({ url: '/rag/admin/sync-cms', method: 'post' })
  },
  status() {
    return request<RagStatus>({ url: '/rag/admin/status', method: 'get' })
  }
}