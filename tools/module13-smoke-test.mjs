/**
 * 模块 13 数据看板冒烟测试。
 * 运行前：后端 8080 已启动、MySQL jwc 已导入演示数据。
 * 运行：node tools/module13-smoke-test.mjs
 */
const BASE = 'http://127.0.0.1:8080'
let pass = 0
let fail = 0

function check(name, condition, detail = '') {
  if (condition) {
    pass += 1
    console.log(`PASS ${name}`)
  } else {
    fail += 1
    console.log(`FAIL ${name} ${detail}`)
  }
}

async function call(path, { method = 'GET', token, body } = {}) {
  const response = await fetch(BASE + path, {
    method,
    headers: {
      ...(body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: body ? JSON.stringify(body) : undefined
  })
  const json = await response.json().catch(() => ({}))
  return { httpStatus: response.status, ...json }
}

async function login(username, password = '123456') {
  const result = await call('/api/auth/login', { method: 'POST', body: { username, password } })
  if (result.code !== 0) throw new Error(`登录失败 ${username}: ${JSON.stringify(result)}`)
  return result.data.token
}

const admin = await login('admin')
const student = await login('20220001')
const teacher = await login('T2001')

const stats = await call('/api/dashboard/stats', { token: admin })
check('admin stats', stats.code === 0 && Number(stats.data.totalStudents) > 0 && Number(stats.data.totalClasses) > 0, JSON.stringify(stats))

const heat = await call('/api/dashboard/selection-heat?limit=5', { token: admin })
check('selection heat', heat.code === 0 && Array.isArray(heat.data) && heat.data.length > 0, JSON.stringify(heat))

const grade = await call('/api/dashboard/grade-distribution', { token: admin })
const gradeTotal = (grade.data || []).reduce((sum, item) => sum + Number(item.count), 0)
check('grade distribution', grade.code === 0 && gradeTotal > 0, `total=${gradeTotal}`)

const gpa = await call('/api/dashboard/gpa-distribution', { token: admin })
check('gpa distribution', gpa.code === 0 && Array.isArray(gpa.data) && gpa.data.length === 6, JSON.stringify(gpa))

const retake = await call('/api/dashboard/retake-trend', { token: admin })
check('retake trend', retake.code === 0 && Array.isArray(retake.data), JSON.stringify(retake))

const warnings = await call('/api/dashboard/warnings', { token: admin })
check('admin warnings', warnings.code === 0 && Number(warnings.data.total) > 0, JSON.stringify(warnings))

const passRate = await call('/api/dashboard/pass-rate', { token: admin })
check(
  'pass rate',
  passRate.code === 0 && Number(passRate.data.rate) >= 0 && Number(passRate.data.rate) <= 100 && Number(passRate.data.total) > 0,
  JSON.stringify(passRate)
)

const credits = await call('/api/dashboard/credit-structure', { token: admin })
check('admin credit structure', credits.code === 0 && Array.isArray(credits.data) && credits.data.length >= 7, JSON.stringify(credits))

const overview = await call('/api/portal/dashboard/overview', { token: student })
check('student overview', overview.code === 0 && overview.data.earnedCredits !== undefined, JSON.stringify(overview))

const gpaTrend = await call('/api/portal/dashboard/gpa-trend', { token: student })
check('student gpa trend', gpaTrend.code === 0 && Array.isArray(gpaTrend.data) && gpaTrend.data.length > 0, JSON.stringify(gpaTrend))

const studentGrade = await call('/api/portal/dashboard/grade-distribution', { token: student })
check('student grade distribution', studentGrade.code === 0 && Array.isArray(studentGrade.data), JSON.stringify(studentGrade))

const studentCredits = await call('/api/portal/dashboard/credits', { token: student })
check('student credits', studentCredits.code === 0 && Array.isArray(studentCredits.data) && studentCredits.data.length >= 7, JSON.stringify(studentCredits))

const studentWarnings = await call('/api/portal/dashboard/warnings', { token: student })
check('student warnings', studentWarnings.code === 0, JSON.stringify(studentWarnings))

const teacherOverview = await call('/api/portal/dashboard/overview', { token: teacher })
check('teacher overview', teacherOverview.code === 0 && Number(teacherOverview.data.classCount) > 0, JSON.stringify(teacherOverview))

const forbidden = await call('/api/dashboard/stats', { token: student })
check('student forbidden admin dashboard', forbidden.httpStatus === 403, JSON.stringify(forbidden))

const anonymous = await call('/api/dashboard/stats')
check('anonymous rejected', anonymous.httpStatus === 401, JSON.stringify(anonymous))

const teacherPortal = await call('/api/portal/dashboard/gpa-trend', { token: teacher })
check('teacher portal endpoint', teacherPortal.code === 0 && Array.isArray(teacherPortal.data), JSON.stringify(teacherPortal))

console.log(`\nPASS=${pass} FAIL=${fail}`)
process.exit(fail === 0 ? 0 : 1)