<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">智能问答知识库</h2>
        <p class="page-subtitle">维护制度、办事指南与通知等问答语料；发布或修改后自动重建切片，师生端立即生效。</p>
      </div>
      <div class="heading-actions">
        <el-button :icon="Refresh" :loading="syncing" @click="syncCms">同步指南/通知</el-button>
        <el-button :icon="RefreshRight" :loading="reindexing" @click="reindexAll">重建全部切片</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增文档</el-button>
      </div>
    </div>

    <div class="stat-grid">
      <div class="stat-card">
        <span class="stat-label">知识文档</span>
        <strong class="stat-value">{{ status?.documentCount ?? '-' }}</strong>
        <span class="stat-hint">已入库文档数</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">检索切片</span>
        <strong class="stat-value">{{ status?.chunkCount ?? '-' }}</strong>
        <span class="stat-hint">按语义段切分</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">检索配置</span>
        <strong class="stat-value">Top {{ status?.topK ?? '-' }}</strong>
        <span class="stat-hint">每次召回片段数</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">生成模型</span>
        <strong class="stat-value model">{{ status?.llmEnabled ? status?.model : '未启用' }}</strong>
        <span class="stat-hint">{{ status?.llmEnabled ? 'DeepSeek/OpenAI 兼容接口' : '仅返回知识库原文摘录' }}</span>
      </div>
    </div>

    <el-card shadow="never" class="table-card">
      <div class="filter-row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索标题或摘要"
          clearable
          style="width: 240px"
          @keyup.enter="load"
        />
        <el-select v-model="query.docType" placeholder="文档类型" clearable style="width: 150px" @change="load">
          <el-option v-for="item in docTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 130px" @change="load">
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已下架" value="OFFLINE" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <el-button :icon="Upload" @click="openUpload">上传文件</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="title" label="文档标题" min-width="260" show-overflow-tooltip />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ docTypeLabel(row.docType) }}</template>
        </el-table-column>
        <el-table-column label="可见范围" width="110">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ visibilityLabel(row.visibility) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="110">
          <template #default="{ row }">
            <span class="source-text">{{ row.sourceType === 'CMS' ? '业务数据同步' : '手工/上传' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="chunkCount" label="切片" width="80" align="center" />
        <el-table-column prop="updateTime" label="更新时间" width="170" />
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row.id)">编辑</el-button>
            <el-button link type="primary" @click="openChunks(row)">切片</el-button>
            <el-button v-if="row.status !== 'PUBLISHED'" link type="success" @click="publish(row.id)">发布</el-button>
            <el-button v-else link type="warning" @click="offline(row.id)">下架</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        class="pager"
        layout="total, sizes, prev, pager, next"
        :page-sizes="[10, 20, 50]"
        :total="total"
        @change="load"
      />
    </el-card>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑知识文档' : '新增知识文档'" width="760px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <div class="form-row">
          <el-form-item label="文档类型" prop="docType">
            <el-select v-model="form.docType" style="width: 180px">
              <el-option v-for="item in docTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="可见范围" prop="visibility">
            <el-select v-model="form.visibility" style="width: 160px">
              <el-option label="全院公开" value="PUBLIC" />
              <el-option label="仅学生" value="STUDENT" />
              <el-option label="仅教师" value="TEACHER" />
              <el-option label="仅管理员" value="ADMIN" />
            </el-select>
          </el-form-item>
          <el-form-item label="限定院系">
            <el-input v-model="form.deptId" placeholder="空=全院" style="width: 130px" />
          </el-form-item>
        </div>
        <el-form-item label="摘要">
          <el-input v-model="form.summary" maxlength="500" show-word-limit placeholder="用于列表展示，可选" />
        </el-form-item>
        <el-form-item label="正文" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="12" maxlength="60000" show-word-limit />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio label="PUBLISHED">发布</el-radio>
            <el-radio label="DRAFT">草稿</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存并重建切片</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="uploadVisible" title="上传知识文件" width="560px" destroy-on-close>
      <el-upload
        drag
        :auto-upload="false"
        :limit="1"
        :on-change="onFileChange"
        :on-remove="() => (uploadFile = null)"
        accept=".txt,.md,.pdf"
      >
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div class="el-upload__text">拖拽文件到此处，或 <em>点击选择</em></div>
        <template #tip>
          <div class="el-upload__tip">支持 txt / md / pdf；上传后自动提取文字并切片，默认发布。</div>
        </template>
      </el-upload>
      <el-form class="upload-form" label-width="82px">
        <el-form-item label="标题">
          <el-input v-model="uploadForm.title" placeholder="空则使用文件名" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="uploadForm.docType" style="width: 180px">
            <el-option v-for="item in docTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="可见范围">
          <el-select v-model="uploadForm.visibility" style="width: 160px">
            <el-option label="全院公开" value="PUBLIC" />
            <el-option label="仅学生" value="STUDENT" />
            <el-option label="仅教师" value="TEACHER" />
            <el-option label="仅管理员" value="ADMIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="限定院系">
          <el-input v-model="uploadForm.deptId" placeholder="空=全院" style="width: 160px" />
        </el-form-item>
        <el-form-item label="摘要">
          <el-input v-model="uploadForm.summary" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="uploading" :disabled="!uploadFile" @click="submitUpload">上传并发布</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="chunkVisible" size="620px" :title="`切片预览 · ${chunkDocTitle}`" destroy-on-close>
      <el-empty v-if="!chunks.length" description="该文档暂无切片，请先发布或重建索引" />
      <div v-else class="chunk-list">
        <div v-for="chunk in chunks" :key="chunk.id" class="chunk-card">
          <div class="chunk-head">
            <span class="chunk-no">片段 {{ chunk.chunkNo }}</span>
            <span class="chunk-size">{{ chunk.charCount }} 字</span>
          </div>
          <div class="chunk-content">{{ chunk.content }}</div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules, type UploadFile, type UploadFiles } from 'element-plus'
import { Plus, Refresh, RefreshRight, Search, Upload, UploadFilled } from '@element-plus/icons-vue'
import {
  ragAdminApi,
  type RagChunk,
  type RagDocument,
  type RagDocumentForm,
  type RagStatus
} from '@/api/rag'

const docTypeOptions = [
  { value: 'REGULATION', label: '规章制度' },
  { value: 'GUIDE', label: '办事指南' },
  { value: 'NOTICE', label: '通知公告' },
  { value: 'PROGRAM', label: '培养方案' },
  { value: 'FAQ', label: '常见问题' },
  { value: 'OTHER', label: '其他' }
]

const loading = ref(false)
const saving = ref(false)
const uploading = ref(false)
const syncing = ref(false)
const reindexing = ref(false)
const rows = ref<RagDocument[]>([])
const total = ref(0)
const status = ref<RagStatus | null>(null)
const editVisible = ref(false)
const uploadVisible = ref(false)
const chunkVisible = ref(false)
const chunkDocTitle = ref('')
const chunks = ref<RagChunk[]>([])
const uploadFile = ref<File | null>(null)
const formRef = ref<FormInstance>()

const query = reactive({ keyword: '', docType: '', status: '', pageNum: 1, pageSize: 10 })
const form = reactive<RagDocumentForm & { id?: string }>({
  id: undefined,
  title: '',
  docType: 'REGULATION',
  visibility: 'PUBLIC',
  deptId: '',
  summary: '',
  content: '',
  status: 'PUBLISHED'
})
const uploadForm = reactive({ title: '', docType: 'GUIDE', visibility: 'PUBLIC', deptId: '', summary: '' })

const rules: FormRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  docType: [{ required: true, message: '请选择类型', trigger: 'change' }],
  visibility: [{ required: true, message: '请选择可见范围', trigger: 'change' }],
  content: [{ required: true, message: '请输入正文', trigger: 'blur' }]
}

async function loadStatus() {
  try {
    status.value = await ragAdminApi.status()
  } catch {
    status.value = null
  }
}

async function load() {
  loading.value = true
  try {
    const page = await ragAdminApi.page({
      keyword: query.keyword || undefined,
      docType: query.docType || undefined,
      status: query.status || undefined,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    })
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, {
    id: undefined,
    title: '',
    docType: 'REGULATION',
    visibility: 'PUBLIC',
    deptId: '',
    summary: '',
    content: '',
    status: 'PUBLISHED'
  })
  editVisible.value = true
}

async function openEdit(id: string) {
  const detail = await ragAdminApi.detail(id)
  Object.assign(form, {
    id: detail.id,
    title: detail.title,
    docType: detail.docType,
    visibility: detail.visibility,
    deptId: detail.deptId || '',
    summary: detail.summary || '',
    content: detail.content,
    status: detail.status
  })
  editVisible.value = true
}

async function submitForm() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    const payload: RagDocumentForm = {
      title: form.title,
      docType: form.docType,
      visibility: form.visibility,
      deptId: form.deptId || null,
      summary: form.summary,
      content: form.content,
      status: form.status
    }
    if (form.id) {
      await ragAdminApi.update(form.id, payload)
    } else {
      await ragAdminApi.create(payload)
    }
    ElMessage.success('保存成功，切片已重建')
    editVisible.value = false
    await Promise.all([load(), loadStatus()])
  } finally {
    saving.value = false
  }
}

function openUpload() {
  uploadFile.value = null
  Object.assign(uploadForm, { title: '', docType: 'GUIDE', visibility: 'PUBLIC', deptId: '', summary: '' })
  uploadVisible.value = true
}

function onFileChange(file: UploadFile, _files: UploadFiles) {
  uploadFile.value = file.raw || null
}

async function submitUpload() {
  if (!uploadFile.value) return
  uploading.value = true
  try {
    await ragAdminApi.upload({
      file: uploadFile.value,
      title: uploadForm.title || undefined,
      docType: uploadForm.docType,
      visibility: uploadForm.visibility,
      deptId: uploadForm.deptId || undefined,
      summary: uploadForm.summary || undefined
    })
    ElMessage.success('上传成功，已自动切片并发布')
    uploadVisible.value = false
    await Promise.all([load(), loadStatus()])
  } finally {
    uploading.value = false
  }
}

async function publish(id: string) {
  await ragAdminApi.publish(id)
  ElMessage.success('已发布')
  await Promise.all([load(), loadStatus()])
}

async function offline(id: string) {
  await ElMessageBox.confirm('下架后该文档不再参与检索，确认继续？', '提示', { type: 'warning' })
  await ragAdminApi.offline(id)
  ElMessage.success('已下架')
  await Promise.all([load(), loadStatus()])
}

async function remove(row: RagDocument) {
  await ElMessageBox.confirm(`确认删除《${row.title}》？切片会一并删除。`, '删除知识文档', { type: 'warning' })
  await ragAdminApi.remove(row.id)
  ElMessage.success('已删除')
  await Promise.all([load(), loadStatus()])
}

async function openChunks(row: RagDocument) {
  chunkDocTitle.value = row.title
  chunks.value = await ragAdminApi.chunks(row.id)
  chunkVisible.value = true
}

async function syncCms() {
  syncing.value = true
  try {
    const count = await ragAdminApi.syncCms()
    ElMessage.success(`已同步 ${count} 篇指南/通知`)
    await Promise.all([load(), loadStatus()])
  } finally {
    syncing.value = false
  }
}

async function reindexAll() {
  await ElMessageBox.confirm('将删除全部切片并按当前正文重建，确认继续？', '重建索引', { type: 'warning' })
  reindexing.value = true
  try {
    const count = await ragAdminApi.reindexAll()
    ElMessage.success(`已重建 ${count} 篇文档的切片`)
    await Promise.all([load(), loadStatus()])
  } finally {
    reindexing.value = false
  }
}

function docTypeLabel(value: string) {
  return docTypeOptions.find((item) => item.value === value)?.label || value
}

function visibilityLabel(value: string) {
  const map: Record<string, string> = {
    PUBLIC: '全院公开',
    STUDENT: '仅学生',
    TEACHER: '仅教师',
    ADMIN: '仅管理员'
  }
  return map[value] || value
}

function statusLabel(value: string) {
  const map: Record<string, string> = { PUBLISHED: '已发布', DRAFT: '草稿', OFFLINE: '已下架' }
  return map[value] || value
}

function statusTagType(value: string) {
  if (value === 'PUBLISHED') return 'success'
  if (value === 'DRAFT') return 'info'
  return 'warning'
}

onMounted(async () => {
  await Promise.all([loadStatus(), load()])
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 16px 18px;
  border: 1px solid rgba(20, 33, 61, 0.06);
  border-radius: var(--jwc-radius);
  background: #fff;
  box-shadow: 0 14px 36px rgba(20, 33, 61, 0.05);
}

.stat-label {
  color: var(--jwc-muted);
  font-size: 12px;
}

.stat-value {
  color: var(--jwc-ink);
  font-size: 24px;
  line-height: 1.2;
}

.stat-value.model {
  font-size: 17px;
}

.stat-hint {
  color: var(--jwc-muted);
  font-size: 11px;
}

.table-card {
  border-radius: var(--jwc-radius);
}

.filter-row {
  display: flex;
  gap: 10px;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.pager {
  margin-top: 16px;
  justify-content: flex-end;
}

.source-text {
  color: var(--jwc-muted);
  font-size: 12px;
}

.form-row {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.upload-icon {
  color: var(--jwc-brand);
  font-size: 40px;
}

.upload-form {
  margin-top: 18px;
}

.chunk-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.chunk-card {
  padding: 14px;
  border: 1px solid rgba(20, 33, 61, 0.08);
  border-radius: 12px;
  background: #fbfcff;
}

.chunk-head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
}

.chunk-no {
  color: var(--jwc-brand-deep);
  font-size: 12px;
  font-weight: 600;
}

.chunk-size {
  color: var(--jwc-muted);
  font-size: 11px;
}

.chunk-content {
  color: var(--jwc-ink);
  font-size: 13px;
  line-height: 1.75;
  white-space: pre-wrap;
}

@media (max-width: 1000px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>