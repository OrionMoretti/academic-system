<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">用户管理</h2>
        <p class="page-subtitle">维护系统账号、用户类型、状态与角色分配，账号密码统一加密存储。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增用户</el-button>
    </div>

    <el-card shadow="never" class="toolbar-card">
      <el-form inline>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="登录名/姓名/手机号" style="width: 220px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="用户类型">
          <el-select v-model="query.userType" clearable placeholder="全部" style="width: 130px">
            <el-option label="管理员" value="ADMIN" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="学生" value="STUDENT" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="username" label="登录名" width="130" />
        <el-table-column prop="realName" label="姓名" width="100" />
        <el-table-column prop="userType" label="类型" width="90">
          <template #default="{ row }">{{ userTypeText(row.userType) }}</template>
        </el-table-column>
        <el-table-column prop="deptName" label="院系" min-width="150" />
        <el-table-column label="角色" min-width="180">
          <template #default="{ row }">
            <el-tag v-for="name in row.roleNames" :key="name" class="mr6" size="small" effect="plain">{{ name }}</el-tag>
            <span v-if="!row.roleNames?.length" class="muted">未分配</span>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130" />
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openRoles(row)">角色</el-button>
            <el-button link type="warning" @click="resetPassword(row)">重置密码</el-button>
            <el-button link :type="row.status === 1 ? 'info' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        class="pager"
        layout="total, sizes, prev, pager, next"
        :total="total"
        :page-sizes="[10, 20, 50]"
        @change="load"
      />
    </el-card>

    <el-dialog v-model="dialog.visible" :title="dialog.id ? '编辑用户' : '新增用户'" width="620px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="登录名" prop="username">
          <el-input v-model="form.username" maxlength="50" :disabled="!!dialog.id" />
        </el-form-item>
        <el-form-item :label="dialog.id ? '新密码' : '初始密码'" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="留空则默认为 123456" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" maxlength="50" />
        </el-form-item>
        <el-form-item label="用户类型" prop="userType">
          <el-select v-model="form.userType" style="width: 180px">
            <el-option label="管理员" value="ADMIN" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="学生" value="STUDENT" />
          </el-select>
        </el-form-item>
        <el-form-item label="院系 ID">
          <el-input-number v-model="form.deptId" :min="1" :controls="false" style="width: 180px" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" maxlength="11" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" maxlength="100" />
        </el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="form.gender">
            <el-radio :label="1">男</el-radio>
            <el-radio :label="2">女</el-radio>
            <el-radio :label="0">未知</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="roleDialog.visible" title="分配角色" width="460px" destroy-on-close>
      <el-checkbox-group v-model="roleDialog.roleIds" class="role-grid">
        <el-checkbox v-for="r in roleOptions" :key="r.id" :label="r.id">{{ r.roleName }}</el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="roleDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRoles">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { roleApi, userApi, type SystemRole, type SystemUser } from '@/api/system'

const loading = ref(false)
const saving = ref(false)
const rows = ref<SystemUser[]>([])
const total = ref(0)
const roleOptions = ref<SystemRole[]>([])

const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', userType: '', status: undefined as number | undefined })
const dialog = reactive({ visible: false, id: 0 })
const roleDialog = reactive({ visible: false, id: 0, roleIds: [] as number[] })
const formRef = ref<FormInstance>()
const form = reactive({
  username: '',
  password: '',
  realName: '',
  userType: 'STUDENT',
  deptId: 1,
  phone: '',
  email: '',
  gender: 1,
  status: 1,
  remark: '',
  roleIds: [] as number[]
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入登录名', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  userType: [{ required: true, message: '请选择用户类型', trigger: 'change' }],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

function userTypeText(type: string) {
  return { ADMIN: '管理员', TEACHER: '教师', STUDENT: '学生', ACADEMIC: '教务管理员', SECRETARY: '教学秘书' }[type] || type
}

async function load() {
  loading.value = true
  try {
    const res = await userApi.page(query)
    rows.value = res.records
    total.value = Number(res.total)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.keyword = ''
  query.userType = ''
  query.status = undefined
  query.pageNum = 1
  load()
}

function openCreate() {
  dialog.id = 0
  Object.assign(form, { username: '', password: '', realName: '', userType: 'STUDENT', deptId: 1, phone: '', email: '', gender: 1, status: 1, remark: '' })
  dialog.visible = true
}

async function openEdit(row: SystemUser) {
  dialog.id = row.id
  const d = await userApi.detail(row.id)
  Object.assign(form, {
    username: d.username,
    password: '',
    realName: d.realName,
    userType: d.userType,
    deptId: d.deptId,
    phone: d.phone || '',
    email: d.email || '',
    gender: d.gender ?? 0,
    status: d.status ?? 1,
    remark: d.remark || ''
  })
  dialog.visible = true
}

async function submit() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = { ...form, password: form.password || undefined, phone: form.phone || '', email: form.email || '' }
    if (dialog.id) {
      await userApi.update(dialog.id, payload)
    } else {
      await userApi.create(payload)
    }
    ElMessage.success('保存成功')
    dialog.visible = false
    await load()
  } finally {
    saving.value = false
  }
}

async function openRoles(row: SystemUser) {
  roleDialog.id = row.id
  roleDialog.roleIds = [...(row.roleIds || [])]
  roleDialog.visible = true
}

async function saveRoles() {
  saving.value = true
  try {
    await userApi.roles(roleDialog.id, roleDialog.roleIds)
    ElMessage.success('角色已更新')
    roleDialog.visible = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: SystemUser) {
  const next = row.status === 1 ? 0 : 1
  await userApi.status(row.id, next)
  ElMessage.success(next === 1 ? '已启用' : '已停用')
  load()
}

async function resetPassword(row: SystemUser) {
  await ElMessageBox.confirm(`确认将 ${row.realName} 的密码重置为 123456？`, '重置密码', { type: 'warning' })
  await userApi.resetPassword(row.id)
  ElMessage.success('密码已重置')
}

async function remove(row: SystemUser) {
  await ElMessageBox.confirm(`确认删除用户 ${row.realName}？删除后不可登录。`, '删除用户', { type: 'warning' })
  await userApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  roleOptions.value = await roleApi.options()
  await load()
})
</script>

<style scoped>
.mr6 { margin-right: 6px; }
.muted { color: var(--jwc-muted); }
.role-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; }
</style>