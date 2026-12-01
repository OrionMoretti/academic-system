<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">教学管理人员联系方式</h2>
        <p class="page-subtitle">维护教务部与各系部教学管理人员信息，师生端按院系展示。</p>
      </div>
      <el-button type="primary" @click="openCreate">新增联系人</el-button>
    </div>

    <el-card shadow="never" class="toolbar-card">
      <el-form inline>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="姓名/职责" style="width: 200px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="院系 ID">
          <el-input v-model="query.deptId" clearable placeholder="如 1" style="width: 120px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="deptName" label="院系" width="160" />
        <el-table-column prop="contactName" label="联系人" width="150" />
        <el-table-column prop="duty" label="职责" min-width="200" />
        <el-table-column prop="phone" label="办公电话" width="150" />
        <el-table-column prop="officeRoom" label="办公地点" width="140" />
        <el-table-column prop="email" label="邮箱" min-width="190" />
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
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

    <el-dialog v-model="dialog.visible" :title="dialog.id ? '编辑联系人' : '新增联系人'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="院系 ID">
          <el-input v-model="form.deptId" placeholder="如 1；留空表示校级" />
        </el-form-item>
        <el-form-item label="联系人" prop="contactName">
          <el-input v-model="form.contactName" maxlength="50" />
        </el-form-item>
        <el-form-item label="职责">
          <el-input v-model="form.duty" maxlength="100" />
        </el-form-item>
        <el-form-item label="办公电话">
          <el-input v-model="form.phone" maxlength="20" />
        </el-form-item>
        <el-form-item label="办公地点">
          <el-input v-model="form.officeRoom" maxlength="100" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" maxlength="100" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  adminContacts,
  createContact,
  deleteContact,
  updateContact,
  type Contact,
  type ContactSave
} from '@/api/cms'

const loading = ref(false)
const saving = ref(false)
const rows = ref<Contact[]>([])
const total = ref(0)
const query = reactive({ keyword: '', deptId: '', pageNum: 1, pageSize: 10 })
const dialog = reactive<{ visible: boolean; id: string }>({ visible: false, id: '' })
const formRef = ref<FormInstance>()
const emptyForm = (): ContactSave => ({
  deptId: null,
  contactName: '',
  duty: '',
  phone: '',
  officeRoom: '',
  email: '',
  sortNo: 0,
  status: 1,
  remark: ''
})
const form = reactive<ContactSave>(emptyForm())
const rules: FormRules = { contactName: [{ required: true, message: '请输入联系人', trigger: 'blur' }] }

async function load() {
  loading.value = true
  try {
    const page = await adminContacts(query)
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}
function reset() {
  query.keyword = ''
  query.deptId = ''
  query.pageNum = 1
  load()
}
function openCreate() {
  Object.assign(form, emptyForm())
  dialog.id = ''
  dialog.visible = true
}
function openEdit(row: Contact) {
  dialog.id = row.id
  Object.assign(form, {
    deptId: row.deptId || null,
    contactName: row.contactName,
    duty: row.duty || '',
    phone: row.phone || '',
    officeRoom: row.officeRoom || '',
    email: row.email || '',
    sortNo: row.sortNo || 0,
    status: row.status ?? 1,
    remark: row.remark || ''
  })
  dialog.visible = true
}
async function save() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    if (dialog.id) await updateContact(dialog.id, { ...form })
    else await createContact({ ...form })
    ElMessage.success('保存成功')
    dialog.visible = false
    await load()
  } finally {
    saving.value = false
  }
}
async function remove(row: Contact) {
  await ElMessageBox.confirm(`确认删除「${row.contactName}」？`, '提示', { type: 'warning' })
  await deleteContact(row.id)
  ElMessage.success('已删除')
  load()
}
onMounted(load)
</script>

<style scoped>
.page {
  padding: 4px;
}
.toolbar-card {
  margin-bottom: 16px;
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
</style>