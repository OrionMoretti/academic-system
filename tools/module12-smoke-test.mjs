/**
 * 模块 12 冒烟测试（Node.js，避免 Windows PowerShell 5.1 对中文脚本的解析问题）。
 * 前置：后端已启动在 8080，sql/02/03/12 已导入。
 * 运行：node tools/module12-smoke-test.mjs
 */
const BASE = 'http://127.0.0.1:8080/api'
let pass = 0
let fail = 0

function assert(name, ok, detail = '') {
  if (ok) {
    pass += 1
    console.log(`PASS  ${name}`)
  } else {
    fail += 1
    console.log(`FAIL  ${name}  ${detail}`)
  }
}

async function login(username) {
  const resp = await fetch(`${BASE}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password: '123456' })
  })
  const body = await resp.json()
  if (body.code !== 0) throw new Error(`login failed: ${username} ${JSON.stringify(body)}`)
  return body.data.token
}

async function call(method, path, token, body) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  const resp = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body)
  })
  const text = await resp.text()
  let json
  try {
    json = JSON.parse(text)
  } catch {
    return { code: resp.status, message: text, data: null }
  }
  return { ...json, httpStatus: resp.status }
}

const admin = await login('admin')
const student = await login('20220001')
const teacher = await login('T2001')

let r = await call('GET', '/cms/notices?pageNum=1&pageSize=10', admin)
assert('admin notice list', r.code === 0 && Number(r.data.total) >= 6, `${r.code}`)

r = await call('GET', '/cms/notices/1', admin)
assert('admin notice detail', r.code === 0 && Boolean(r.data.title), `${r.code}`)

r = await call('GET', '/cms/guides?pageNum=1&pageSize=10', admin)
assert('admin guide list', r.code === 0 && Number(r.data.total) >= 5, `${r.code}`)

r = await call('GET', '/cms/contacts?pageNum=1&pageSize=20', admin)
assert('admin contact list', r.code === 0 && Number(r.data.total) >= 8, `${r.code}`)

r = await call('GET', '/cms/messages?pageNum=1&pageSize=10', admin)
assert('admin message list', r.code === 0 && Number(r.data.total) >= 2, `${r.code}`)

r = await call('GET', '/cms/messages/1/thread', admin)
assert('admin message thread', r.code === 0 && r.data.replies.length >= 1, `${r.code}`)

const notice = {
  title: 'Smoke test notice',
  noticeType: 'NORMAL',
  summary: 'Smoke summary',
  content: '<p>Smoke body</p>',
  targetType: 'ALL',
  topFlag: 0,
  publishNow: false,
  remark: 'smoke test'
}
r = await call('POST', '/cms/notices', admin, notice)
assert('admin create draft notice', r.code === 0 && Number(r.data) > 0, `${r.code} ${r.message}`)
const newId = r.code === 0 ? Number(r.data) : 0

if (newId > 0) {
  notice.title = 'Smoke test notice updated'
  r = await call('PUT', `/cms/notices/${newId}`, admin, notice)
  assert('admin update notice', r.code === 0, `${r.code} ${r.message}`)
  r = await call('POST', `/cms/notices/${newId}/publish`, admin)
  assert('admin publish notice', r.code === 0, `${r.code} ${r.message}`)
  r = await call('POST', `/cms/notices/${newId}/close`, admin)
  assert('admin close notice', r.code === 0, `${r.code} ${r.message}`)
  r = await call('DELETE', `/cms/notices/${newId}`, admin)
  assert('admin delete notice', r.code === 0, `${r.code} ${r.message}`)
} else {
  for (const name of ['update notice', 'publish notice', 'close notice', 'delete notice']) assert(name, false, 'no created id')
}

r = await call('GET', '/cms/notices?pageNum=1&pageSize=10', admin)
assert('notice count back to 6', r.code === 0 && Number(r.data.total) === 6, `${r.code} ${r.data?.total}`)

r = await call('GET', '/portal/notices?pageNum=1&pageSize=10', student)
assert('student notice list', r.code === 0 && Number(r.data.total) >= 6, `${r.code}`)

r = await call('GET', '/portal/notices/important', student)
assert('student important notices', r.code === 0 && r.data.length >= 2, `${r.code}`)

r = await call('GET', '/portal/notices/unread-count', student)
// 种子数据中 6 条可见通知，冒烟/截图可能已读掉部分；这里只验证接口返回非负整数，具体已读数在 M12-03 用例中验证
assert('student unread count', r.code === 0 && Number(r.data) >= 0, `${r.code} ${r.data}`)

r = await call('GET', '/portal/notices/1', student)
assert('student notice detail and read', r.code === 0 && r.data.readFlag === true, `${r.code}`)

r = await call('GET', '/portal/guides', student)
assert('student guide list', r.code === 0 && r.data.length >= 5, `${r.code}`)

r = await call('GET', '/portal/contacts', student)
assert('student contact list', r.code === 0 && r.data.length >= 8, `${r.code}`)

r = await call('GET', '/portal/messages?pageNum=1&pageSize=10', student)
assert('student message list', r.code === 0 && Number(r.data.total) >= 2, `${r.code}`)

r = await call('GET', '/portal/messages/responders', student)
assert('student responders', r.code === 0 && r.data.length >= 1, `${r.code}`)

r = await call('GET', '/portal/messages/1/thread', student)
assert('student message thread', r.code === 0 && r.data.replies.length >= 1, `${r.code}`)

r = await call('GET', '/cms/notices?pageNum=1&pageSize=10', student)
assert('student cannot admin cms', r.code === 403 || r.code === 40301, `${r.code}`)

r = await call('GET', '/portal/notices?pageNum=1&pageSize=10', teacher)
assert('teacher can read notices', r.code === 0, `${r.code}`)

r = await call('GET', '/portal/notices?pageNum=1&pageSize=10', '')
assert('no token 401', r.code === 401 || r.code === 40101, `${r.code}`)

r = await call('POST', '/cms/notices', admin, {
  title: 'Bad type',
  content: '<p>x</p>',
  noticeType: 'BAD',
  targetType: 'ALL',
  topFlag: 0,
  publishNow: false
})
assert('invalid notice type rejected', r.httpStatus === 400 || r.code === 40001 || r.code === 42390, `${r.code} http=${r.httpStatus}`)

r = await call('PUT', '/auth/password', student, { oldPassword: 'wrong', newPassword: 'Test1234' })
assert('wrong old password rejected', r.code === 40105, `${r.code} ${r.message}`)

r = await call('POST', '/cms/notices', admin, {
  title: '',
  content: '',
  noticeType: 'NORMAL',
  targetType: 'ALL',
  topFlag: 0,
  publishNow: false
})
assert('blank notice rejected', r.httpStatus === 400 || r.code === 40001, `${r.code} http=${r.httpStatus}`)

console.log(`PASS=${pass} FAIL=${fail}`)
process.exitCode = fail === 0 ? 0 : 1