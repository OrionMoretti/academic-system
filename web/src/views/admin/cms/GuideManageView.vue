<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">办事指南管理</h2>
        <p class="page-subtitle">维护学籍、成绩、选课等业务办理说明，供师生端查阅。</p>
      </div>
      <el-button type="primary" @click="openCreate">新建指南</el-button>
    </div>

    <el-card shadow="never" class="toolbar-card">
      <el-form inline>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="标题/内容" style="width: 220px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="query.category" clearable placeholder="如：学籍办理" style="width: 160px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="title" label="标题" min-width="220" />
        <el-table-column prop="category" label="分类" width="130" />
        <el-table-column prop="sortNo" label="排序" width="80" />
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="publishTime" label="更新时间" width="170" />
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

    <el-dialog v-model="dialog.visible" :title="dialog.id ? '编辑指南' : '新建指南'" width="680px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="form.category" maxlength="50" placeholder="学籍办理 / 成绩证明 / 选课 / 毕业 / 其他" />
        </el-form-item>
        <el-form-item label="正文" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="9" placeholder="支持基础 HTML" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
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
  adminGuides,
  createGuide,
  deleteGuide,
  updateGuide,
  type Guide,
  type GuideSave
} from '@/api/cms'

const loading = ref(false)
const saving = ref(false)
const rows = ref<Guide[]>([])
const total = ref(0)
const query = reactive({ keyword: '', category: '', pageNum: 1, pageSize: 10 })
const dialog = reactive<{ visible: boolean; id: string }>({ visible: false, id: '' })
const formRef = ref<FormInstance>()
const emptyForm = (): GuideSave => ({ title: '', category: '', content: '', sortNo: 0, status: 1, remark: '' })
const form = reactive<GuideSave>(emptyForm())
const rules: FormRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入正文', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const page = await adminGuides(query)
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}
function reset() {
  query.keyword = ''
  query.category = ''
  query.pageNum = 1
  load()
}
function openCreate() {
  Object.assign(form, emptyForm())
  dialog.id = ''
  dialog.visible = true
}
function openEdit(row: Guide) {
  dialog.id = row.id
  Object.assign(form, {
    title: row.title,
    category: row.category || '',
    content: row.content,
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
    if (dialog.id) await updateGuide(dialog.id, { ...form })
    else await createGuide({ ...form })
    ElMessage.success('保存成功')
    dialog.visible = false
    await load()
  } finally {
    saving.value = false
  }
}
async function remove(row: Guide) {
  await ElMessageBox.confirm(`确认删除「${row.title}」？`, '提示', { type: 'warning' })
  await deleteGuide(row.id)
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