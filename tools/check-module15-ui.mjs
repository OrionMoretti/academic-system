/** 模块 15 页面 DOM 冒烟检查（不截图，只读页面文本/元素数量）。 */
import path from 'node:path'

const CDP = 'http://127.0.0.1:9222'
const APP = 'http://127.0.0.1:5174'
const API = 'http://127.0.0.1:8080'
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

async function login(username, password) {
  const response = await fetch(`${API}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  })
  const body = await response.json()
  if (!body?.data?.token) throw new Error(`登录失败: ${JSON.stringify(body)}`)
  return body.data.token
}

async function newTarget() {
  const response = await fetch(`${CDP}/json/new?${encodeURIComponent(`${APP}/login`)}`, { method: 'PUT' })
  return response.json()
}

async function connect(target) {
  const socket = new WebSocket(target.webSocketDebuggerUrl)
  const pending = new Map()
  let seq = 0
  await new Promise((resolve, reject) => {
    socket.addEventListener('open', resolve)
    socket.addEventListener('error', reject)
  })
  socket.addEventListener('message', (event) => {
    const message = JSON.parse(event.data)
    if (message.id && pending.has(message.id)) {
      const { resolve, reject } = pending.get(message.id)
      pending.delete(message.id)
      message.error ? reject(new Error(JSON.stringify(message.error))) : resolve(message.result)
    }
  })
  const send = (method, params = {}) =>
    new Promise((resolve, reject) => {
      const id = ++seq
      pending.set(id, { resolve, reject })
      socket.send(JSON.stringify({ id, method, params }))
    })
  return { send, close: () => socket.close() }
}

async function evaluate(cdp, expression) {
  const result = await cdp.send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
  return result.result?.value
}

async function open(cdp, token, url) {
  await cdp.send('Page.navigate', { url: `${APP}/login` })
  await sleep(800)
  await cdp.send('Runtime.evaluate', {
    expression: `localStorage.setItem('jwc_token', ${JSON.stringify(token)}); location.href = ${JSON.stringify(APP + url)}`
  })
  await sleep(4200)
}

async function run(username, password, url, inspect) {
  const token = await login(username, password)
  const target = await newTarget()
  const cdp = await connect(target)
  await cdp.send('Page.enable')
  await cdp.send('Runtime.enable')
  try {
    await open(cdp, token, url)
    const value = await inspect(cdp)
    console.log(JSON.stringify({ username, url, ...value }, null, 2))
  } finally {
    cdp.close()
    await fetch(`${CDP}/json/close/${target.id}`)
  }
}

await run('20220001', '123456', '/portal/rag', async (cdp) => {
  await evaluate(cdp, `document.querySelector('.conversation-item')?.click()`)
  await sleep(1800)
  return {
    title: await evaluate(cdp, `document.querySelector('.page-title')?.textContent`),
    conversationCount: await evaluate(cdp, `document.querySelectorAll('.conversation-item').length`),
    messageCount: await evaluate(cdp, `document.querySelectorAll('.message-row').length`),
    citationCount: await evaluate(cdp, `document.querySelectorAll('.citation-card').length`),
    answer: await evaluate(cdp, `document.querySelectorAll('.answer-text')[1]?.textContent?.slice(0, 120) || document.querySelector('.answer-text')?.textContent?.slice(0, 120)`),
    statusText: await evaluate(cdp, `document.querySelector('.status-meta')?.textContent`)
  }
})

await run('admin', '123456', '/admin/rag', async (cdp) => ({
  title: await evaluate(cdp, `document.querySelector('.page-title')?.textContent`),
  statCards: await evaluate(cdp, `document.querySelectorAll('.stat-card').length`),
  tableRows: await evaluate(cdp, `document.querySelectorAll('.el-table__body tbody tr').length`),
  pageText: await evaluate(cdp, `document.body.innerText.slice(0, 500)`)
}))