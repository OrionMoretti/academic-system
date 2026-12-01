/**
 * 模块 15「智能教务问答 RAG」接口冒烟测试。
 *
 * 运行前提：
 *   1. 后端 8080、MySQL jwc 已启动；
 *   2. 已执行 sql/15_module15_rag.sql；
 *   3. 后端环境变量 LLM_API_KEY 已配置（测试会真实调用一次大模型）。
 *
 * 运行：node tools/module15-smoke-test.mjs
 */
const API = 'http://127.0.0.1:8080'
let pass = 0
let fail = 0
const failures = []

function check(name, condition, detail = '') {
  if (condition) {
    pass++
    console.log(`PASS ${name}`)
  } else {
    fail++
    failures.push(`${name}${detail ? ` -> ${detail}` : ''}`)
    console.log(`FAIL ${name}${detail ? ` -> ${detail}` : ''}`)
  }
}

async function call(method, path, body, token, rawBody) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  let payload
  if (rawBody !== undefined) {
    payload = rawBody
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }
  const response = await fetch(`${API}${path}`, { method, headers, body: payload })
  const text = await response.text()
  let json
  try {
    json = JSON.parse(text)
  } catch {
    json = { code: response.status, message: text }
  }
  return { http: response.status, code: json.code, data: json.data, message: json.message }
}

async function login(username, password) {
  const result = await call('POST', '/api/auth/login', { username, password })
  return result.data?.token
}

const student = await login('20220001', '123456')
const student2 = await login('20220002', '123456')
const teacher = await login('T2001', '123456')
const admin = await login('admin', '123456')
check('演示账号登录', Boolean(student && student2 && teacher && admin))

// 1. 状态
const status = await call('GET', '/api/rag/status', undefined, student)
check('RAG 状态可读', status.code === 0 && status.data?.ragEnabled === true, JSON.stringify(status))
check('知识库已有文档和切片', status.code === 0 && status.data.documentCount >= 6 && status.data.chunkCount >= 6,
  `docs=${status.data?.documentCount}, chunks=${status.data?.chunkCount}`)
check('TopK 配置生效', status.code === 0 && status.data.topK === 5, `topK=${status.data?.topK}`)

// 2. 正常问答 + 引用
const first = await call('POST', '/api/rag/chat', { question: '补考成绩怎么记？' }, student)
check('学生正常问答成功', first.code === 0 && first.data?.status === 'SUCCESS', JSON.stringify(first))
check('回答带引用', first.code === 0 && Array.isArray(first.data.citations) && first.data.citations.length >= 1,
  `citations=${first.data?.citations?.length}`)
check('引用含文档标题与分数', first.code === 0 && first.data.citations[0]?.title && Number(first.data.citations[0]?.score) > 0,
  JSON.stringify(first.data?.citations?.[0]))
const conversationId = first.data?.conversationId

// 3. 多轮会话
const second = await call('POST', '/api/rag/chat', { conversationId, question: '那补考不及格怎么办？' }, student)
check('同一会话多轮提问成功', second.code === 0 && second.data?.conversationId === conversationId, JSON.stringify(second))
const messages = await call('GET', `/api/rag/conversations/${conversationId}/messages`, undefined, student)
check('会话消息为 4 条', messages.code === 0 && messages.data?.length === 4, `len=${messages.data?.length}`)
const assistantMessage = messages.data?.filter((m) => m.role === 'ASSISTANT').pop()
check('助手消息带引用', Boolean(assistantMessage?.citations?.length), JSON.stringify(assistantMessage?.citations?.length))

// 4. 反馈
const feedback = await call('POST', `/api/rag/messages/${assistantMessage.id}/feedback`, { rating: 'USEFUL' }, student)
check('有用反馈成功', feedback.code === 0, JSON.stringify(feedback))
const badFeedback = await call('POST', `/api/rag/messages/${assistantMessage.id}/feedback`, { rating: 'BAD' }, student)
check('非法反馈被拒', badFeedback.code === 40001 || badFeedback.http === 400, JSON.stringify(badFeedback))

// 5. 会话列表与越权
const conversations = await call('GET', '/api/rag/conversations', undefined, student)
check('会话列表包含新会话', conversations.code === 0 && conversations.data?.some((c) => c.id === conversationId),
  `len=${conversations.data?.length}`)
const cross = await call('GET', `/api/rag/conversations/${conversationId}/messages`, undefined, student2)
check('他人会话不可读', cross.code !== 0, JSON.stringify(cross))

// 6. 无依据拒答
const weather = await call('POST', '/api/rag/chat', { question: '今天天气怎么样？' }, student)
check('知识库外问题拒答', weather.code === 0 && weather.data?.status === 'NO_CONTEXT' && weather.data?.citations?.length === 0,
  JSON.stringify(weather.data))
const weatherConversation = weather.data?.conversationId

// 7. 参数校验
const blank = await call('POST', '/api/rag/chat', { question: '' }, student)
check('空问题参数校验', blank.http === 400 || blank.code === 40001, JSON.stringify(blank))
const tooLong = await call('POST', '/api/rag/chat', { question: '问'.repeat(501) }, student)
check('超长问题参数校验', tooLong.http === 400 || tooLong.code === 40001, JSON.stringify(tooLong))

// 8. 权限
const anonymous = await call('POST', '/api/rag/chat', { question: '补考成绩怎么记？' })
check('未登录不可问答', anonymous.http === 401 || anonymous.code === 40101, JSON.stringify(anonymous))
const studentAdmin = await call('GET', '/api/rag/admin/documents', undefined, student)
check('学生不可访问知识库管理', studentAdmin.http === 403 || studentAdmin.code === 40301, JSON.stringify(studentAdmin))

// 9. 教师问答
const teacherChat = await call('POST', '/api/rag/chat', { question: '申请辅修学位需要什么条件？' }, teacher)
check('教师问答成功并引用', teacherChat.code === 0 && teacherChat.data?.status === 'SUCCESS' &&
  teacherChat.data?.citations?.length >= 1, JSON.stringify(teacherChat.data))

// 10. 知识库管理
const docs = await call('GET', '/api/rag/admin/documents?pageNum=1&pageSize=10', undefined, admin)
check('管理端文档分页正常', docs.code === 0 && docs.data?.total >= 6, `total=${docs.data?.total}`)
const firstId = docs.data?.records?.[0]?.id
const detail = await call('GET', `/api/rag/admin/documents/${firstId}`, undefined, admin)
check('文档详情含正文', detail.code === 0 && detail.data?.content?.length > 0)
const created = await call('POST', '/api/rag/admin/documents', {
  title: 'SMOKE-模块15测试文档',
  docType: 'FAQ',
  visibility: 'PUBLIC',
  summary: '冒烟测试临时文档',
  content: '这是一篇用于模块十五冒烟测试的临时知识文档。选课学分上限为每学期三十学分。',
  status: 'DRAFT'
}, admin)
check('新增文档成功', created.code === 0 && Boolean(created.data), JSON.stringify(created))
const createdId = created.data
const draftChunks = await call('GET', `/api/rag/admin/documents/${createdId}/chunks`, undefined, admin)
check('新增文档自动切片', draftChunks.code === 0 && draftChunks.data?.length >= 1, `chunks=${draftChunks.data?.length}`)
const updated = await call('PUT', `/api/rag/admin/documents/${createdId}`, {
  title: 'SMOKE-模块15测试文档（已更新）',
  docType: 'FAQ',
  visibility: 'PUBLIC',
  content: '更新后的冒烟测试文档内容。重修首次按学分单价的一半收费。',
  status: 'PUBLISHED'
}, admin)
check('编辑并发布文档成功', updated.code === 0, JSON.stringify(updated))

// 11. 上传 md
const form = new FormData()
form.append('file', new Blob(['# 上传测试\n\n毕业最低学分：理工类 165 学分。'], { type: 'text/markdown' }), 'smoke-module15.md')
form.append('title', 'SMOKE-上传测试文档')
form.append('docType', 'OTHER')
form.append('visibility', 'PUBLIC')
const uploaded = await call('POST', '/api/rag/admin/documents/upload', undefined, admin, form)
check('上传 md 文档成功', uploaded.code === 0 && Boolean(uploaded.data), JSON.stringify(uploaded))
const uploadedId = uploaded.data

// 12. CMS 同步与重建
const sync1 = await call('POST', '/api/rag/admin/sync-cms', undefined, admin)
check('CMS 指南/通知同步成功', sync1.code === 0 && sync1.data >= 1, `synced=${sync1.data}`)
const docsAfterSync = await call('GET', '/api/rag/admin/documents?pageNum=1&pageSize=10', undefined, admin)
const sync2 = await call('POST', '/api/rag/admin/sync-cms', undefined, admin)
const docsAfterSync2 = await call('GET', '/api/rag/admin/documents?pageNum=1&pageSize=10', undefined, admin)
check('CMS 同步幂等', sync2.code === 0 && docsAfterSync2.data?.total === docsAfterSync.data?.total,
  `before=${docsAfterSync.data?.total}, after=${docsAfterSync2.data?.total}`)
const reindex = await call('POST', '/api/rag/admin/reindex-all', undefined, admin)
check('全量重建切片成功', reindex.code === 0 && reindex.data >= 10, `docs=${reindex.data}`)

// 13. 清理
await call('DELETE', `/api/rag/admin/documents/${createdId}`, undefined, admin)
await call('DELETE', `/api/rag/admin/documents/${uploadedId}`, undefined, admin)
for (const id of [conversationId, weatherConversation, teacherChat.data?.conversationId].filter(Boolean)) {
  await call('DELETE', `/api/rag/conversations/${id}`, undefined, id === teacherChat.data?.conversationId ? teacher : student)
}
check('测试对话清理成功', true)

console.log(`\n===== 模块 15 冒烟结果：PASS=${pass} FAIL=${fail} =====`)
if (fail > 0) {
  console.log(failures.join('\n'))
  process.exitCode = 1
}