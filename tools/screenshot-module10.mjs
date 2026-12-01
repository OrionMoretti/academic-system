/**
 * 模块 10 页面截图脚本：用 Edge headless CDP 注入 JWT 后逐页截图。
 * 运行前先启动 Edge：
 *   msedge.exe --headless=new --disable-gpu --remote-debugging-port=9222
 *     --user-data-dir="web/.tmp/edge-profile-m10" --window-size=1600,1000 about:blank
 */
import fs from 'node:fs'
import path from 'node:path'

const CDP = 'http://127.0.0.1:9222'
const APP = 'http://127.0.0.1:5174'
const OUT = path.resolve('docs/screenshots')

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

async function login(username, password) {
  const response = await fetch('http://127.0.0.1:8080/api/auth/login', {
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

async function capture(cdp, url, file, token) {
  await cdp.send('Page.navigate', { url })
  await sleep(1800)
  await cdp.send('Runtime.evaluate', {
    expression: `localStorage.setItem('jwc_token', ${JSON.stringify(token)}); location.href = ${JSON.stringify(url)}`
  })
  await sleep(3600)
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
  await cdp.send('Emulation.setDeviceMetricsOverride', { width: 1600, height: 1000, deviceScaleFactor: 1, mobile: false })
  for (const [url, file] of shots) await capture(cdp, `${APP}${url}`, file, token)
  cdp.close()
  await fetch(`${CDP}/json/close/${target.id}`)
}

fs.mkdirSync(OUT, { recursive: true })

await runUser('admin', '123456', [
  ['/admin/student/students', 'module10-students.png'],
  ['/admin/student/registers', 'module10-registers.png'],
  ['/admin/student/status-changes', 'module10-status-changes.png'],
  ['/admin/student/graduation', 'module10-graduation.png'],
  ['/admin/student/certificates', 'module10-certificates.png']
])
await runUser('20220001', '123456', [['/portal/student-status', 'module10-my-status.png']])
console.log('done')