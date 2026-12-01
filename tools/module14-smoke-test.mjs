/**
 * 模块 14 系统管理冒烟测试。
 * 运行前：后端 8080 已启动、MySQL jwc 已导入演示数据。
 * 运行：node tools/module14-smoke-test.mjs
 */
const BASE = 'http://127.0.0.1:8080'
const stamp = String(Date.now()).slice(-8)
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
const created = { userId: null, roleId: null, menuId: null }

try {
  // 用户管理
  let result = await call('/api/system/users/page?pageNum=1&pageSize=10', { token: admin })
  check('user page', result.code === 0 && Number(result.data.total) > 0 && Array.isArray(result.data.records), JSON.stringify(result))

  result = await call('/api/system/users/1', { token: admin })
  check('user detail', result.code === 0 && result.data.id && Array.isArray(result.data.roleIds), JSON.stringify(result))

  const username = `t14_${stamp}`
  result = await call('/api/system/users', {
    token: admin,
    method: 'POST',
    body: {
      username,
      password: 'Test123456',
      realName: '模块14冒烟',
      userType: 'STUDENT',
      deptId: 1,
      phone: `139${stamp}`,
      email: `${username}@example.com`,
      gender: 1,
      status: 1,
      remark: '自动化冒烟测试账号'
    }
  })
  created.userId = Number(result.data)
  check('user create', result.code === 0 && created.userId > 0, JSON.stringify(result))

  result = await call(`/api/system/users/${created.userId}`, {
    token: admin,
    method: 'PUT',
    body: {
      username,
      realName: '模块14冒烟改',
      userType: 'STUDENT',
      deptId: 1,
      phone: `139${stamp}`,
      email: `${username}@example.com`,
      gender: 1,
      status: 1,
      remark: '已编辑'
    }
  })
  check('user update', result.code === 0, JSON.stringify(result))

  result = await call(`/api/system/users/${created.userId}/roles`, {
    token: admin,
    method: 'PUT',
    body: [5]
  })
  check('user assign roles', result.code === 0, JSON.stringify(result))

  result = await call(`/api/system/users/${created.userId}/status?status=0`, { token: admin, method: 'PUT' })
  check('user disable', result.code === 0, JSON.stringify(result))

  result = await call(`/api/system/users/${created.userId}/reset-password`, { token: admin, method: 'PUT' })
  check('user reset password', result.code === 0, JSON.stringify(result))

  result = await call(`/api/system/users/${created.userId}`, { token: admin, method: 'DELETE' })
  check('user delete', result.code === 0, JSON.stringify(result))
  created.userId = null

  result = await call('/api/system/users', {
    token: admin,
    method: 'POST',
    body: { username: 'a', password: '1', realName: '', userType: 'BAD', phone: '1', status: 9 }
  })
  check('user invalid parameters rejected', result.httpStatus === 400 || result.code === 40001, JSON.stringify(result))

  // 角色管理
  result = await call('/api/system/roles/page?pageNum=1&pageSize=10', { token: admin })
  check('role page', result.code === 0 && Number(result.data.total) >= 5, JSON.stringify(result))

  result = await call('/api/system/roles/options', { token: admin })
  check('role options', result.code === 0 && Array.isArray(result.data) && result.data.length >= 5, JSON.stringify(result))

  result = await call('/api/system/roles', {
    token: admin,
    method: 'POST',
    body: {
      roleCode: `R14_${stamp}`,
      roleName: `模块14冒烟角色${stamp}`,
      dataScope: 'SELF',
      sortNo: 99,
      status: 1,
      remark: '自动化冒烟测试角色'
    }
  })
  created.roleId = Number(result.data)
  check('role create', result.code === 0 && created.roleId > 0, JSON.stringify(result))

  result = await call(`/api/system/roles/${created.roleId}/menus`, {
    token: admin,
    method: 'PUT',
    body: [1, 2]
  })
  check('role assign menus', result.code === 0, JSON.stringify(result))

  result = await call(`/api/system/roles/${created.roleId}`, { token: admin, method: 'DELETE' })
  check('role delete', result.code === 0, JSON.stringify(result))
  created.roleId = null

  // 菜单管理
  result = await call('/api/system/menus/tree', { token: admin })
  check('menu tree', result.code === 0 && Array.isArray(result.data) && result.data.length > 0, JSON.stringify(result))

  result = await call('/api/system/menus/current', { token: admin })
  check('current menus', result.code === 0 && Array.isArray(result.data) && result.data.length > 0, JSON.stringify(result))

  result = await call('/api/system/menus', {
    token: admin,
    method: 'POST',
    body: {
      parentId: 0,
      menuName: `冒烟菜单${stamp}`,
      menuType: 'MENU',
      path: `/smoke-${stamp}`,
      component: null,
      perm: null,
      icon: null,
      sortNo: 99,
      visible: 1,
      keepAlive: 0,
      status: 1,
      remark: '自动化冒烟测试菜单'
    }
  })
  created.menuId = Number(result.data)
  check('menu create', result.code === 0 && created.menuId > 0, JSON.stringify(result))

  result = await call(`/api/system/menus/${created.menuId}`, { token: admin, method: 'DELETE' })
  check('menu delete', result.code === 0, JSON.stringify(result))
  created.menuId = null

  // 字典
  result = await call('/api/system/dicts/types/page?pageNum=1&pageSize=10', { token: admin })
  check('dict type page', result.code === 0 && Number(result.data.total) >= 10, JSON.stringify(result))

  result = await call('/api/system/dicts/types', { token: admin })
  const firstType = result.data?.[0]
  check('dict type list', result.code === 0 && Array.isArray(result.data) && result.data.length >= 10, JSON.stringify(result))

  if (firstType) {
    result = await call(`/api/system/dicts/data/by-code/${firstType.dictCode}`, { token: admin })
    check('dict by code', result.code === 0 && Array.isArray(result.data), JSON.stringify(result))
  } else {
    check('dict by code', false, '没有字典类型')
  }

  // 规则参数
  result = await call('/api/system/rule-configs/groups', { token: admin })
  check('rule groups', result.code === 0 && Array.isArray(result.data) && result.data.length >= 10, JSON.stringify(result))

  result = await call('/api/system/rule-configs/page?pageNum=1&pageSize=10', { token: admin })
  check('rule config page', result.code === 0 && Number(result.data.total) >= 100, JSON.stringify(result))

  const rule = result.data?.records?.[0]
  if (rule) {
    result = await call(`/api/system/rule-configs/${rule.id}`, {
      token: admin,
      method: 'PUT',
      body: { configValue: rule.configValue, changeReason: '模块14自动化冒烟：同值校验' }
    })
    check('rule config update', result.code === 0, JSON.stringify(result))

    result = await call(`/api/system/rule-configs/${rule.id}/history`, { token: admin })
    check('rule config history', result.code === 0 && Array.isArray(result.data) && result.data.length > 0, JSON.stringify(result))
  } else {
    check('rule config update', false, '没有规则参数')
    check('rule config history', false, '没有规则参数')
  }

  // 日志
  result = await call('/api/system/logs/oper/page?pageNum=1&pageSize=10', { token: admin })
  check('oper log page', result.code === 0 && Number(result.data.total) > 0, JSON.stringify(result))

  result = await call('/api/system/logs/login/page?pageNum=1&pageSize=10', { token: admin })
  check('login log page', result.code === 0 && Number(result.data.total) > 0, JSON.stringify(result))

  // 认证与权限
  result = await call('/api/system/users/page?pageNum=1&pageSize=10')
  check('anonymous rejected', result.httpStatus === 401, JSON.stringify(result))

  result = await call('/api/system/users/page?pageNum=1&pageSize=10', { token: student })
  check('student forbidden system management', result.httpStatus === 403, JSON.stringify(result))

  result = await call('/api/system/users/page?pageNum=1&pageSize=10', { token: teacher })
  check('teacher forbidden system management', result.httpStatus === 403, JSON.stringify(result))
} finally {
  if (created.userId) await call(`/api/system/users/${created.userId}`, { token: admin, method: 'DELETE' })
  if (created.roleId) await call(`/api/system/roles/${created.roleId}`, { token: admin, method: 'DELETE' })
  if (created.menuId) await call(`/api/system/menus/${created.menuId}`, { token: admin, method: 'DELETE' })
}

console.log(`\nPASS=${pass} FAIL=${fail}`)
process.exit(fail === 0 ? 0 : 1)