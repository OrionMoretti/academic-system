<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">统考成绩管理</h2>
        <p class="page-subtitle">维护计算机等级、英语等级等统考成绩，支持 CSV 批量导入与导出。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" :icon="Plus" @click="openCreateDialog">新增成绩</el-button>
        <el-button :icon="Upload" @click="openImportDialog">导入 CSV</el-button>
        <el-button :icon="Download" :loading="exporting" @click="handleExport">导出 CSV</el-button>
      </div>
    </div>

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">当前筛选记录</div>
        <div class="value">{{ page.total }}</div>
      </div>
      <div class="summary-item">
        <div class="label">本页平均分</div>
        <div class="value primary">{{ averageScore }}</div>
      </div>
      <div class="summary-item">
        <div class="label">本页最高分</div>
        <div class="value success">{{ highestScore }}</div>
      </div>
      <div class="summary-item">
        <div class="label">本页有效成绩</div>
        <div class="value">{{ validCount }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="query.examType" placeholder="全部考试类型" class="filter" clearable @change="handleSearch">
          <el-option v-for="option in UNIFIED_EXAM_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="学号 / 姓名 / 考试名称 / 证书编号"
          class="filter filter-wide"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe class="data-table" empty-text="暂无统考成绩">
        <el-table-column prop="studentNo" label="学号" width="140" show-overflow-tooltip />
        <el-table-column prop="studentName" label="姓名" width="110" show-overflow-tooltip />
        <el-table-column label="考试类型" width="130">
          <template #default="{ row }">
            <el-tag :type="unifiedExamTypeTagType(row.examType)" effect="plain" size="small">
              {{ unifiedExamTypeLabel(row.examType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="examName" label="考试名称" min-width="170" show-overflow-tooltip />
        <el-table-column label="考试日期" width="120">
          <template #default="{ row }">{{ row.examDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="分数" width="90">
          <template #default="{ row }">
            <span class="score-text">{{ row.score ?? '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="等级结果" width="110">
          <template #default="{ row }">{{ row.levelResult || '-' }}</template>
        </el-table-column>
        <el-table-column prop="certificateNo" label="证书编号" min-width="150" show-overflow-tooltip />
        <el-table-column label="来源" width="100">
          <template #default="{ row }">{{ sourceLabel(row.source) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'VALID' ? 'success' : 'danger'" effect="light" size="small">
              {{ UNIFIED_SCORE_STATUS_LABELS[row.status as UnifiedScoreStatus] || row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEditDialog(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          :total="page.total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="loadScores"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 新增 / 编辑统考成绩 -->
    <el-dialog
      v-model="formVisible"
      :title="isEditing ? '编辑统考成绩' : '新增统考成绩'"
      width="660px"
      destroy-on-close
      @closed="handleFormClosed"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px">
        <!-- 新增时需要先选学期、教学班、学生，后端无学生下拉接口，故通过教学班学生名单选择 -->
        <template v-if="!isEditing">
          <el-form-item label="学期">
            <el-select v-model="form.termId" placeholder="请选择学期" class="form-control" @change="handleTermChange">
              <el-option v-for="option in termOptions" :key="option.id" :label="option.name" :value="option.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="教学班" prop="classId">
            <el-select
              v-model="form.classId"
              placeholder="请选择教学班"
              class="form-control"
              filterable
              :loading="classLoading"
              @change="handleClassChange"
            >
              <el-option v-for="option in classOptions" :key="option.id" :label="option.name" :value="option.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="学生" prop="studentId">
            <el-select
              v-model="form.studentId"
              placeholder="请选择学生"
              class="form-control"
              filterable
              :loading="studentLoading"
            >
              <el-option
                v-for="student in studentOptions"
                :key="student.studentId"
                :label="`${student.studentNo} ${student.studentName}`"
                :value="student.studentId"
              />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item v-else label="学生">
          <span class="readonly-text">{{ editingStudentLabel }}</span>
        </el-form-item>
        <el-form-item label="考试类型" prop="examType">
          <el-select v-model="form.examType" placeholder="请选择考试类型" class="form-control">
            <el-option v-for="option in UNIFIED_EXAM_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="考试名称" prop="examName">
          <el-input v-model="form.examName" maxlength="100" show-word-limit placeholder="例如：2026 年上半年全国计算机等级考试" />
        </el-form-item>
        <el-form-item label="考试日期" prop="examDate">
          <el-date-picker
            v-model="form.examDate"
            type="date"
            value-format="YYYY-MM-DD"
            format="YYYY-MM-DD"
            placeholder="请选择考试日期"
            class="form-control"
          />
        </el-form-item>
        <el-form-item label="分数" prop="score">
          <el-input v-model="form.score" placeholder="0 - 999，可留空" class="form-control" />
        </el-form-item>
        <el-form-item label="等级结果">
          <el-input v-model="form.levelResult" maxlength="20" placeholder="例如：合格 / 优秀 / 二级" class="form-control" />
        </el-form-item>
        <el-form-item label="证书编号">
          <el-input v-model="form.certificateNo" maxlength="50" placeholder="证书编号，可留空" class="form-control" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="备注信息，可留空" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- CSV 导入 -->
    <el-dialog v-model="importVisible" title="导入统考成绩 CSV" width="680px" destroy-on-close @closed="handleImportClosed">
      <el-alert type="info" :closable="false" class="import-tip">
        <template #title>
          CSV 首行表头需为：学号,考试类型,考试名称,考试日期,分数,等级结果,证书编号。考试类型取值：COMPUTER_LEVEL / ENGLISH_LEVEL / OTHER。
        </template>
      </el-alert>
      <el-upload
        ref="uploadRef"
        drag
        accept=".csv"
        :auto-upload="false"
        :limit="1"
        :on-change="handleImportFileChange"
        :on-remove="handleImportFileRemove"
        :on-exceed="handleImportExceed"
      >
        <el-icon class="upload-icon"><UploadFilled /></el-icon>
        <div class="el-upload__text">将 CSV 文件拖到此处，或<em>点击选择文件</em></div>
        <template #tip>
          <div class="el-upload__tip">仅支持 .csv 文件，选择后点击下方「开始导入」，不会自动上传。</div>
        </template>
      </el-upload>

      <div v-if="importResult" class="import-result">
        <el-alert
          :type="importResult.errors.length > 0 ? 'warning' : 'success'"
          :closable="false"
          :title="`导入完成：新增 ${importResult.success} 条，更新 ${importResult.updated} 条，失败 ${importResult.errors.length} 条`"
        />
        <el-table
          v-if="importResult.errors.length > 0"
          :data="importResult.errors"
          class="error-table"
          size="small"
          border
          empty-text="没有失败记录"
          max-height="260"
        >
          <el-table-column prop="line" label="行号" width="90" />
          <el-table-column prop="message" label="失败原因" min-width="360" show-overflow-tooltip />
        </el-table>
      </div>

      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :loading="importing" :disabled="!importFile" @click="submitImport">开始导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
/**
 * 管理端 - 统考成绩管理。
 * 支持分页查询、新增 / 编辑 / 删除统考成绩，以及 CSV 批量导入导出。
 * 新增成绩时后端未提供学生下拉接口，改为选择学期、教学班后从班级学生名单中选择学生。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules, type UploadFile, type UploadInstance } from 'element-plus'
import { Download, Plus, RefreshLeft, Search, Upload, UploadFilled } from '@element-plus/icons-vue'
import { fetchCurrentTerm, fetchOptions, type BaseOption } from '@/api/base'
import {
  createUnifiedScore,
  deleteUnifiedScore,
  exportUnifiedScores,
  fetchUnifiedScores,
  importUnifiedScores,
  UNIFIED_EXAM_TYPE_LABELS,
  UNIFIED_SCORE_STATUS_LABELS,
  UNIFIED_SOURCE_LABELS,
  updateUnifiedScore,
  type UnifiedExamType,
  type UnifiedImportResult,
  type UnifiedScoreRow,
  type UnifiedScoreSaveInput,
  type UnifiedScoreStatus
} from '@/api/exams'
import { fetchClassStudents, fetchTeachingClassOptions, type ClassStudentRow, type TeachingClassOption } from '@/api/teaching'
import { exportFilename, saveBlob } from '@/utils/download'

/** 统考类型下拉选项 */
const UNIFIED_EXAM_TYPE_OPTIONS: Array<{ value: UnifiedExamType; label: string }> = [
  { value: 'COMPUTER_LEVEL', label: UNIFIED_EXAM_TYPE_LABELS.COMPUTER_LEVEL },
  { value: 'ENGLISH_LEVEL', label: UNIFIED_EXAM_TYPE_LABELS.ENGLISH_LEVEL },
  { value: 'OTHER', label: UNIFIED_EXAM_TYPE_LABELS.OTHER }
]

/** 表单数据结构：新增时含学期 / 教学班等选择字段，保存时只提交后端需要的字段 */
interface UnifiedScoreForm {
  termId: string
  classId: string
  studentId: string
  examType: UnifiedExamType
  examName: string
  examDate: string
  score: string
  levelResult: string
  certificateNo: string
  remark: string
}

const loading = ref(false)
const rows = ref<UnifiedScoreRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 10, total: 0 })
const query = reactive({ examType: '', keyword: '' })

/* ------------------------------ 统计（基于当前页） ------------------------------ */
const scoreNumbers = computed(() => {
  return rows.value
    .map((row) => Number(row.score))
    .filter((value) => Number.isFinite(value) && value >= 0)
})

const averageScore = computed(() => {
  if (scoreNumbers.value.length === 0) return '—'
  const sum = scoreNumbers.value.reduce((acc, value) => acc + value, 0)
  return (sum / scoreNumbers.value.length).toFixed(1)
})

const highestScore = computed(() => {
  if (scoreNumbers.value.length === 0) return '—'
  return String(Math.max(...scoreNumbers.value))
})

const validCount = computed(() => rows.value.filter((row) => row.status === 'VALID').length)

/* ------------------------------ 新增 / 编辑弹窗 ------------------------------ */
const formVisible = ref(false)
const saving = ref(false)
const editingId = ref('')
const editingStudentLabel = ref('')
const formRef = ref<FormInstance>()
const isEditing = computed(() => editingId.value !== '')
const termOptions = ref<BaseOption[]>([])
const classOptions = ref<TeachingClassOption[]>([])
const studentOptions = ref<ClassStudentRow[]>([])
const classLoading = ref(false)
const studentLoading = ref(false)

const form = reactive<UnifiedScoreForm>({
  termId: '',
  classId: '',
  studentId: '',
  examType: 'COMPUTER_LEVEL',
  examName: '',
  examDate: '',
  score: '',
  levelResult: '',
  certificateNo: '',
  remark: ''
})

/** 分数校验：可留空，填写时必须是 0 - 999 的数字 */
function validateScore(_rule: unknown, value: string, callback: (error?: string | Error) => void): void {
  if (!value) {
    callback()
    return
  }
  const numeric = Number(value)
  if (!Number.isFinite(numeric) || numeric < 0 || numeric > 999) {
    callback(new Error('分数需为 0 - 999 的数字'))
    return
  }
  callback()
}

/** 新增时教学班必选 */
function validateClass(_rule: unknown, _value: string, callback: (error?: string | Error) => void): void {
  if (!isEditing.value && !form.classId) {
    callback(new Error('请选择教学班'))
    return
  }
  callback()
}

/** 新增时学生必选 */
function validateStudent(_rule: unknown, _value: string, callback: (error?: string | Error) => void): void {
  if (!isEditing.value && !form.studentId) {
    callback(new Error('请选择学生'))
    return
  }
  callback()
}

const formRules: FormRules = {
  classId: [{ validator: validateClass, trigger: 'change' }],
  studentId: [{ validator: validateStudent, trigger: 'change' }],
  examType: [{ required: true, message: '请选择考试类型', trigger: 'change' }],
  examName: [{ required: true, message: '请输入考试名称', trigger: 'blur' }],
  examDate: [{ required: true, message: '请选择考试日期', trigger: 'change' }],
  score: [{ validator: validateScore, trigger: 'blur' }]
}

/* ------------------------------ CSV 导入 ------------------------------ */
const importVisible = ref(false)
const importing = ref(false)
const importFile = ref<File | null>(null)
const importResult = ref<UnifiedImportResult | null>(null)
const uploadRef = ref<UploadInstance>()

const exporting = ref(false)

/** 统考类型中文 */
function unifiedExamTypeLabel(value: string): string {
  return UNIFIED_EXAM_TYPE_LABELS[value as UnifiedExamType] || value || '-'
}

/** 统考类型标签颜色 */
function unifiedExamTypeTagType(value: string): '' | 'success' | 'warning' | 'info' {
  if (value === 'COMPUTER_LEVEL') return 'success'
  if (value === 'ENGLISH_LEVEL') return 'warning'
  return 'info'
}

/** 成绩来源中文 */
function sourceLabel(value: string): string {
  return UNIFIED_SOURCE_LABELS[value] || value || '-'
}

/** 加载统考成绩分页 */
async function loadScores(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchUnifiedScores({
      examType: query.examType || undefined,
      keyword: query.keyword.trim() || undefined,
      pageNum: page.pageNum,
      pageSize: page.pageSize
    })
    rows.value = result.records
    page.total = Number(result.total) || 0
  } catch {
    rows.value = []
    page.total = 0
  } finally {
    loading.value = false
  }
}

/** 查询 */
async function handleSearch(): Promise<void> {
  page.pageNum = 1
  await loadScores()
}

/** 重置筛选 */
async function handleReset(): Promise<void> {
  query.examType = ''
  query.keyword = ''
  page.pageNum = 1
  await loadScores()
}

/** 分页大小变化 */
async function handleSizeChange(): Promise<void> {
  page.pageNum = 1
  await loadScores()
}

/** 加载学期下拉 */
async function loadTermOptions(): Promise<void> {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
}

/** 加载教学班下拉 */
async function loadClassOptions(): Promise<void> {
  classLoading.value = true
  try {
    classOptions.value = await fetchTeachingClassOptions(form.termId || undefined)
  } catch {
    classOptions.value = []
  } finally {
    classLoading.value = false
  }
}

/** 学期变化后重新加载教学班并清空学生 */
async function handleTermChange(): Promise<void> {
  form.classId = ''
  form.studentId = ''
  studentOptions.value = []
  await loadClassOptions()
}

/** 教学班变化后加载学生名单 */
async function handleClassChange(): Promise<void> {
  form.studentId = ''
  studentOptions.value = []
  if (!form.classId) return
  studentLoading.value = true
  try {
    studentOptions.value = await fetchClassStudents(form.classId)
  } catch {
    studentOptions.value = []
  } finally {
    studentLoading.value = false
  }
}

/** 重置表单为默认值 */
function resetForm(): void {
  form.termId = ''
  form.classId = ''
  form.studentId = ''
  form.examType = 'COMPUTER_LEVEL'
  form.examName = ''
  form.examDate = ''
  form.score = ''
  form.levelResult = ''
  form.certificateNo = ''
  form.remark = ''
  editingStudentLabel.value = ''
}

/** 打开新增弹窗 */
async function openCreateDialog(): Promise<void> {
  editingId.value = ''
  resetForm()
  formVisible.value = true
  await loadTermOptions()
  if (termOptions.value.length > 0) {
    form.termId = termOptions.value[0]?.id ?? ''
  }
  try {
    const current = await fetchCurrentTerm()
    if (current?.id) form.termId = current.id
  } catch {
    // 当前学期获取失败时保留学期下拉第一项
  }
  await loadClassOptions()
}

/** 打开编辑弹窗 */
function openEditDialog(row: UnifiedScoreRow): void {
  editingId.value = row.id
  resetForm()
  form.studentId = row.studentId
  form.examType = row.examType
  form.examName = row.examName
  form.examDate = row.examDate || ''
  form.score = row.score ?? ''
  form.levelResult = row.levelResult || ''
  form.certificateNo = row.certificateNo || ''
  form.remark = row.remark || ''
  editingStudentLabel.value = `${row.studentNo} ${row.studentName}`
  formVisible.value = true
}

/** 弹窗关闭后清理校验状态 */
function handleFormClosed(): void {
  formRef.value?.clearValidate()
}

/** 提交新增 / 编辑 */
async function submitForm(): Promise<void> {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  const payload: UnifiedScoreSaveInput = {
    studentId: form.studentId,
    examType: form.examType,
    examName: form.examName.trim(),
    examDate: form.examDate || undefined,
    score: form.score.trim() || undefined,
    levelResult: form.levelResult.trim() || undefined,
    certificateNo: form.certificateNo.trim() || undefined,
    remark: form.remark.trim() || undefined
  }
  saving.value = true
  try {
    if (isEditing.value) {
      await updateUnifiedScore(editingId.value, payload)
      ElMessage.success('统考成绩已更新')
    } else {
      await createUnifiedScore(payload)
      ElMessage.success('统考成绩已新增')
    }
    formVisible.value = false
    await loadScores()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    saving.value = false
  }
}

/** 删除成绩 */
async function handleDelete(row: UnifiedScoreRow): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `确定删除 ${row.studentNo} ${row.studentName} 的「${row.examName}」统考成绩吗？删除后不可恢复。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteUnifiedScore(row.id)
    ElMessage.success('统考成绩已删除')
    if (rows.value.length === 1 && page.pageNum > 1) page.pageNum -= 1
    await loadScores()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

/** 导出 CSV */
async function handleExport(): Promise<void> {
  exporting.value = true
  try {
    const blob = await exportUnifiedScores(query.examType || undefined)
    saveBlob(blob, exportFilename('统考成绩', 'csv'))
    ElMessage.success('统考成绩导出成功')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '导出失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

/** 打开导入弹窗 */
function openImportDialog(): void {
  importFile.value = null
  importResult.value = null
  importVisible.value = true
}

/** 选择导入文件 */
function handleImportFileChange(file: UploadFile): void {
  if (!file.raw) {
    ElMessage.warning('未能读取所选文件，请重新选择')
    return
  }
  if (!file.name.toLowerCase().endsWith('.csv')) {
    ElMessage.warning('请选择 .csv 格式的文件')
    uploadRef.value?.clearFiles()
    return
  }
  importFile.value = file.raw
  importResult.value = null
}

/** 移除导入文件 */
function handleImportFileRemove(): void {
  importFile.value = null
}

/** 超出文件数量限制 */
function handleImportExceed(): void {
  ElMessage.warning('一次只能选择一个 CSV 文件，请先移除已选文件')
}

/** 执行导入 */
async function submitImport(): Promise<void> {
  if (!importFile.value) {
    ElMessage.warning('请先选择要导入的 CSV 文件')
    return
  }
  importing.value = true
  try {
    const result = await importUnifiedScores(importFile.value)
    importResult.value = result
    if (result.errors.length === 0) {
      ElMessage.success(`导入完成：新增 ${result.success} 条，更新 ${result.updated} 条`)
    } else {
      ElMessage.warning(`导入完成，其中 ${result.errors.length} 条失败，请查看失败明细`)
    }
    await loadScores()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    importing.value = false
  }
}

/** 导入弹窗关闭后清理状态 */
function handleImportClosed(): void {
  importFile.value = null
  importResult.value = null
  uploadRef.value?.clearFiles()
}

onMounted(async () => {
  await loadScores()
})
</script>

<style scoped>
.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.heading-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.filter {
  width: 170px;
}

.filter-wide {
  width: 280px;
}

.data-table {
  width: 100%;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.form-control {
  width: 100%;
}

.readonly-text {
  color: var(--jwc-text);
}

.score-text {
  font-weight: 700;
  color: var(--jwc-brand);
}

.import-tip {
  margin-bottom: 16px;
}

.upload-icon {
  font-size: 42px;
  color: var(--jwc-muted);
}

.import-result {
  margin-top: 16px;
}

.error-table {
  margin-top: 12px;
  width: 100%;
}

@media (max-width: 900px) {
  .filter,
  .filter-wide {
    width: 100%;
  }
}
</style>