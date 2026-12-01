/**
 * 模块 15 页面截图脚本：用 Edge headless CDP 注入 JWT 后截图。
 * 运行前先启动 Edge（复用 9222 端口即可）。
 */
import fs from 'node:fs'
import path from 'node:path'

const CDP = 'http://127.0.0.1:9222'
const APP = 'http://127.0.0.1:5174'
const OUT = path.resolve('docs/screenshots')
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

async function createTarget(url) {
  const response = await fetch(`${CDP}/json/new?${encodeURIComponent(url)}`, { method: 'PUT' })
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

async function chat(token, question) {
  const response = await fetch(`${API}/api/rag/chat`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`
    },
    body: JSON.stringify({ question })
  })
  const body = await response.json()
  if (body.code !== 0) throw new Error(`问答失败: ${JSON.stringify(body)}`)
  return body.data
}

async function capture(cdp, url, file, token, afterNavigate) {
  await cdp.send('Page.navigate', { url: `${APP}/login` })
  await sleep(1000)
  await cdp.send('Runtime.evaluate', {
    expression: `localStorage.setItem('jwc_token', ${JSON.stringify(token)}); location.href = ${JSON.stringify(APP + url)}`
  })
  await sleep(4200)
  if (afterNavigate) {
    await afterNavigate(cdp)
  }
  const { data } = await cdp.send('Page.captureScreenshot', { format: 'png' })
  fs.writeFileSync(path.join(OUT, file), Buffer.from(data, 'base64'))
  console.log(`saved ${file}`)
}

async function runUser(username, password, shots) {
  const token = await login(username, password)
  const target = await createTarget(`${APP}/login`)
  const cdp = await connect(target)
  await cdp.send('Page.enable')
  await cdp.send('Runtime.enable')
  await cdp.send('Emulation.setDeviceMetricsOverride', {
    width: 1600,
    height: 1000,
    deviceScaleFactor: 1,
    mobile: false
  })
  for (const shot of shots) {
    await capture(cdp, shot.url, shot.file, token, shot.afterNavigate)
  }
  cdp.close()
  await fetch(`${CDP}/json/close/${target.id}`)
}

fs.mkdirSync(OUT, { recursive: true })

const studentToken = await login('20220001', '123456')
const answer = await chat(studentToken, '补考成绩怎么记？')
console.log(`seed chat status=${answer.status}, citations=${answer.citations?.length ?? 0}`)

await runUser('20220001', '123456', [
  {
    url: '/portal/rag',
    file: 'module15-rag-chat.png',
    afterNavigate: async (cdp) => {
      await cdp.send('Runtime.evaluate', {
        expression: `document.querySelector('.conversation-item')?.click()`
      })
      await sleep(2200)
    }
  }
])

await runUser('admin', '123456', [
  { url: '/admin/rag', file: 'module15-knowledge-base.png' }
])

console.log('done')