<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">通知管理</h2>
        <p class="page-subtitle">发布考试、教学、学籍等重要通知，支持置顶与定向范围。</p>
      </div>
      <el-button type="primary" @click="openCreate">新建通知</el-button>
    </div>

    <el-card shadow="never" class="toolbar-card">
      <el-form inline>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" clearable placeholder="标题/摘要" style="width: 200px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="query.noticeType" clearable placeholder="全部" style="width: 130px">
            <el-option label="普通通知" value="NORMAL" />
            <el-option label="重要通知" value="IMPORTANT" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 130px">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已关闭" value="CLOSED" />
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
        <el-table-column prop="title" label="标题" min-width="260">
          <template #default="{ row }">
            <div class="title-cell">
              <el-tag v-if="row.topFlag === 1" type="danger" size="small" effect="plain">置顶</el-tag>
              <el-tag v-if="row.noticeType === 'IMPORTANT'" type="warning" size="small" effect="plain">重要</el-tag>
              <span>{{ row.title }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="targetType" label="范围" width="100" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PUBLISHED' ? 'success' : row.status === 'CLOSED' ? 'info' : 'warning'">
              {{ statusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="publishTime" label="发布时间" width="170" />
        <el-table-column prop="expireTime" label="过期时间" width="170" />
        <el-table-column prop="readCount" label="阅读" width="80" />
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="success" @click="publish(row)">发布</el-button>
            <el-button v-if="row.status === 'PUBLISHED'" link type="warning" @click="close(row)">关闭</el-button>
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

    <el-dialog v-model="dialog.visible" :title="dialog.id ? '编辑通知' : '新建通知'" width="720px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="通知类型" prop="noticeType">
          <el-radio-group v-model="form.noticeType">
            <el-radio label="NORMAL">普通通知</el-radio>
            <el-radio label="IMPORTANT">重要通知</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="摘要">
          <el-input v-model="form.summary" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="正文" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="7" placeholder="支持基础 HTML，输出前会过滤脚本" />
        </el-form-item>
        <el-form-item label="定向范围">
          <el-select v-model="form.targetType" style="width: 150px">
            <el-option label="全体" value="ALL" />
            <el-option label="院系" value="DEPT" />
            <el-option label="角色" value="ROLE" />
            <el-option label="指定用户" value="USER" />
          </el-select>
          <el-input
            v-if="form.targetType !== 'ALL'"
            v-model="form.targetId"
            class="target-input"
            placeholder="目标 ID（院系/角色/用户）"
          />
        </el-form-item>
        <el-form-item label="过期时间">
          <el-date-picker
            v-model="form.expireTime"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="不填表示长期有效"
            style="width: 240px"
          />
        </el-form-item>
        <el-form-item label="置顶">
          <el-switch v-model="form.topFlag" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="立即发布">
          <el-switch v-model="form.publishNow" />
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
  adminNotices,
  closeNotice,
  createNotice,
  deleteNotice,
  publishNotice,
  updateNotice,
  type Notice,
  type NoticeSave
} from '@/api/cms'

const loading = ref(false)
const saving = ref(false)
const rows = ref<Notice[]>([])
const total = ref(0)
const query = reactive({ keyword: '', noticeType: '', status: '', pageNum: 1, pageSize: 10 })
const dialog = reactive<{ visible: boolean; id: string }>({ visible: false, id: '' })
const formRef = ref<FormInstance>()
const emptyForm = (): NoticeSave => ({
  title: '',
  noticeType: 'NORMAL',
  summary: '',
  content: '',
  targetType: 'ALL',
  targetId: null,
  topFlag: 0,
  expireTime: null,
  publishNow: false,
  remark: ''
})
const form = reactive<NoticeSave>(emptyForm())
const rules: FormRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入正文', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const page = await adminNotices(query)
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.keyword = ''
  query.noticeType = ''
  query.status = ''
  query.pageNum = 1
  load()
}

function openCreate() {
  Object.assign(form, emptyForm())
  dialog.id = ''
  dialog.visible = true
}

function openEdit(row: Notice) {
  dialog.id = row.id
  Object.assign(form, {
    title: row.title,
    noticeType: row.noticeType,
    summary: row.summary || '',
    content: row.content || '',
    targetType: row.targetType || 'ALL',
    targetId: row.targetId || null,
    topFlag: row.topFlag || 0,
    expireTime: row.expireTime || null,
    publishNow: false,
    remark: row.remark || ''
  })
  dialog.visible = true
}

async function save() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    if (dialog.id) await updateNotice(dialog.id, { ...form })
    else await createNotice({ ...form })
    ElMessage.success('保存成功')
    dialog.visible = false
    await load()
  } finally {
    saving.value = false
  }
}

async function publish(row: Notice) {
  await publishNotice(row.id)
  ElMessage.success('已发布')
  load()
}

async function close(row: Notice) {
  await ElMessageBox.confirm(`确认关闭「${row.title}」？关闭后师生端不再展示。`, '提示', { type: 'warning' })
  await closeNotice(row.id)
  ElMessage.success('已关闭')
  load()
}

async function remove(row: Notice) {
  await ElMessageBox.confirm(`确认删除「${row.title}」？`, '提示', { type: 'warning' })
  await deleteNotice(row.id)
  ElMessage.success('已删除')
  load()
}

function statusText(status?: string) {
  return status === 'PUBLISHED' ? '已发布' : status === 'CLOSED' ? '已关闭' : '草稿'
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
.title-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.pager {
  margin-top: 16px;
  justify-content: flex-end;
}
.target-input {
  width: 220px;
  margin-left: 12px;
}
</style>