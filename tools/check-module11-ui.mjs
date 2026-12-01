/**
 * 模块 11 页面 DOM 冒烟：检查学业预警页面标题、表格行数与控制台异常。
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
    expression: `JSON.stringify({ url: location.href, title: document.querySelector('.page-title')?.textContent ?? '', rows: document.querySelectorAll('.el-table__row').length, cards: document.querySelectorAll('.summary-item').length, text: document.body.innerText.slice(0, 1000) })`,
    returnByValue: true
  })
  const info = JSON.parse(String(result?.value ?? '{}'))
  const text = String(info.text ?? '')
  const title = String(info.title ?? '').trim() || '(未找到标题)'
  const ok = title.includes(expected)
  console.log(`${ok ? 'PASS' : 'FAIL'} ${path} url=${info.url} title=${title} rows=${info.rows} cards=${info.cards} chars=${text.length}`)
  if (!ok) console.log(text.replace(/\n/g, ' | '))
  if (cdp.errors.length) console.log(`  console: ${cdp.errors.slice(0, 5).join(' || ')}`)
  cdp.close()
  await fetch(`${CDP}/json/close/${cdp.target.id}`)
}

async function checkAdminDetail() {
  const token = await login('admin', '123456')
  const cdp = await connect()
  await cdp.send('Page.navigate', { url: `${APP}/login` })
  await sleep(1500)
  await cdp.send('Runtime.evaluate', { expression: `localStorage.setItem('jwc_token', ${JSON.stringify(token)}); location.href = ${JSON.stringify(`${APP}/admin/warnings`)}` })
  await sleep(4500)
  await cdp.send('Runtime.evaluate', {
    expression: `[...document.querySelectorAll('.el-tabs__item')].find((el) => el.textContent.includes('预警名单'))?.click()`
  })
  await sleep(2200)
  await cdp.send('Runtime.evaluate', {
    expression: `[...document.querySelectorAll('button')].find((el) => el.textContent.trim() === '详情' && el.offsetParent !== null)?.click()`
  })
  await sleep(5000)
  const { result } = await cdp.send('Runtime.evaluate', {
    expression: `JSON.stringify({ drawer: !!document.querySelector('.el-drawer'), loading: document.querySelectorAll('.el-drawer .el-loading-mask').length, token: (localStorage.getItem('jwc_token') || '').slice(0, 16), rows: document.querySelectorAll('.el-table__row').length, text: document.querySelector('.el-drawer')?.innerText.slice(0, 800) ?? '' })`,
    returnByValue: true
  })
  const info = JSON.parse(String(result?.value ?? '{}'))
  const text = String(info.text ?? '')
  const ok = Boolean(info.drawer) && text.includes('跟进记录') && text.includes('通知记录')
  console.log(`${ok ? 'PASS' : 'FAIL'} /admin/warnings detail drawer drawer=${info.drawer} loading=${info.loading} token=${info.token} rows=${info.rows} chars=${text.length}`)
  if (!ok) console.log(text.replace(/\n/g, ' | '))
  if (cdp.errors.length) console.log(`  console: ${cdp.errors.slice(0, 3).join(' || ')}`)
  const apiCheck = await cdp.send('Runtime.evaluate', {
    expression: `fetch('/api/warnings/records/34', { headers: { Authorization: 'Bearer ' + (localStorage.getItem('jwc_token') || '') } }).then(async (r) => JSON.stringify({ status: r.status, body: (await r.text()).slice(0, 240) }))`,
    awaitPromise: true,
    returnByValue: true
  })
  console.log(`  api detail: ${apiCheck.result?.value}`)
  cdp.close()
  await fetch(`${CDP}/json/close/${cdp.target.id}`)
}

await check('admin', '/admin/warnings', '学业预警')
await checkAdminDetail()
await check('20220020', '/portal/warnings', '学业预警')
console.log('done')