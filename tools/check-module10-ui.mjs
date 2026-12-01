/**
 * 模块 10 页面 DOM 冒烟：逐页检查标题、关键文本与浏览器控制台错误。
 * 需先启动 Edge CDP（9222）与 Vite（5174）和后端（8080）。
 */
const CDP = 'http://127.0.0.1:9222'
const APP = 'http://127.0.0.1:5174'
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function login(username, password) {
  const response = await fetch('http://127.0.0.1:8080/api/auth/login', {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  })
  const body = await response.json()
  if (!body?.data?.token) throw new Error(`login failed ${username}`)
  return body.data.token
}

async function connect() {
  const target = await fetch(`${CDP}/json/new?${encodeURIComponent(`${APP}/login`)}`, { method: 'PUT' }).then((r) => r.json())
  const socket = new WebSocket(target.webSocketDebuggerUrl)
  const pending = new Map()
  let seq = 0
  const errors = []
  await new Promise((resolve, reject) => {
    socket.addEventListener('open', resolve)
    socket.addEventListener('error', reject)
  })
  socket.addEventListener('message', (event) => {
    const message = JSON.parse(event.data)
    if (message.method === 'Runtime.exceptionThrown') errors.push(message.params.exceptionDetails?.exception?.description ?? message.params.exceptionDetails?.text ?? 'exception')
    if (message.method === 'Log.entryAdded' && message.params.entry.level === 'error') errors.push(message.params.entry.text)
    if (message.id && pending.has(message.id)) {
      const item = pending.get(message.id)
      pending.delete(message.id)
      message.error ? item.reject(new Error(JSON.stringify(message.error))) : item.resolve(message.result)
    }
  })
  const send = (method, params = {}) => new Promise((resolve, reject) => {
    const id = ++seq
    pending.set(id, { resolve, reject })
    socket.send(JSON.stringify({ id, method, params }))
  })
  await send('Page.enable')
  await send('Runtime.enable')
  await send('Log.enable')
  return { target, send, errors, close: () => socket.close() }
}

async function check(user, path, expected) {
  const token = await login(user, '123456')
  const cdp = await connect()
  await cdp.send('Page.navigate', { url: `${APP}/login` })
  await sleep(1500)
  await cdp.send('Runtime.evaluate', { expression: 'localStorage.clear()' })
  await cdp.send('Runtime.evaluate', { expression: `localStorage.setItem('jwc_token', ${JSON.stringify(token)}); location.href = ${JSON.stringify(`${APP}${path}`)}` })
  await sleep(5000)
  const { result } = await cdp.send('Runtime.evaluate', {
    expression: `JSON.stringify({ url: location.href, title: document.querySelector('.page-title')?.textContent ?? '', rows: document.querySelectorAll('.el-table__row').length, text: document.body.innerText.slice(0, 800) })`,
    returnByValue: true
  })
  const info = JSON.parse(String(result?.value ?? '{}'))
  const text = String(info.text ?? '')
  const title = String(info.title ?? '').trim() || '(未找到标题)'
  const ok = title.includes(expected)
  console.log(`${ok ? 'PASS' : 'FAIL'} ${path} url=${info.url} title=${title} rows=${info.rows} chars=${text.length}`)
  if (!ok) console.log(text.replace(/\n/g, ' | '))
  if (cdp.errors.length) console.log(`  console: ${cdp.errors.slice(0, 5).join(' || ')}`)
  cdp.close()
  await fetch(`${CDP}/json/close/${cdp.target.id}`)
}

await check('admin', '/admin/student/students', '学生主档')
await check('admin', '/admin/student/registers', '学期注册')
await check('admin', '/admin/student/status-changes', '学籍异动')
await check('admin', '/admin/student/graduation', '毕业审核')
await check('admin', '/admin/student/certificates', '毕业与结业证书')
await check('20220001', '/portal/student-status', '我的学籍')
console.log('done')