<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">成绩审核</h2>
        <p class="page-subtitle">成绩批次经系部初审、教务复审后发布；驳回后由教师修改并重新提交。</p>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-radio-group v-model="status" class="status-tabs" @change="handleStatusChange">
          <el-radio-button v-for="option in statusOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </el-radio-button>
        </el-radio-group>
        <div class="filters-right">
          <el-select v-model="termId" placeholder="全部学期" class="term-filter" clearable @change="handleSearch">
            <el-option v-for="term in terms" :key="term.id" :label="termLabel(term)" :value="term.id" />
          </el-select>
          <el-button :icon="Refresh" @click="loadBatches">刷新</el-button>
        </div>
      </div>
    </el-card>

    <el-card class="panel" shadow="never">
      <el-table v-loading="loading" :data="batches" stripe class="data-table" empty-text="暂无成绩批次">
        <el-table-column label="批次号" prop="batchNo" width="170" show-overflow-tooltip />
        <el-table-column label="教学班" prop="classCode" width="130" show-overflow-tooltip />
        <el-table-column label="课程" prop="courseName" min-width="150" show-overflow-tooltip />
        <el-table-column label="教师" prop="teacherName" width="100" />
        <el-table-column label="学期" prop="termName" width="130" show-overflow-tooltip />
        <el-table-column label="人数" prop="studentCount" width="76" align="right" />
        <el-table-column label="提交时间" width="170">
          <template #default="{ row }">{{ formatDateTimeText(row.submitTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="batchStatusMeta(row.status).type" effect="light" size="small">
              {{ batchStatusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="250" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="row.status === 'SUBMITTED'" link type="success" @click="handleApprove(row)">
              系部初审通过
            </el-button>
            <el-button v-if="row.status === 'DEPT_APPROVED'" link type="success" @click="handleApprove(row)">
              教务复审通过
            </el-button>
            <el-button
              v-if="row.status === 'SUBMITTED' || row.status === 'DEPT_APPROVED'"
              link
              type="danger"
              @click="handleReject(row)"
            >
              驳回
            </el-button>
            <el-button link type="warning" @click="handleExport(row)">导出</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          background
          layout="total, sizes, prev, pager, next"
          :total="page.total"
          :page-sizes="[10, 20, 50]"
          @current-change="loadBatches"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-drawer v-model="detailVisible" title="批次详情" size="780px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="批次号">{{ detail.batchNo || '—' }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="batchStatusMeta(detail.status).type" effect="light" size="small">
                {{ batchStatusMeta(detail.status).label }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="教学班">{{ detail.classCode || '—' }}</el-descriptions-item>
            <el-descriptions-item label="课程">{{ detail.courseName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="学期">{{ detail.termName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="学生人数">{{ detail.studentCount }}</el-descriptions-item>
            <el-descriptions-item label="提交时间">{{ formatDateTimeText(detail.submitTime) }}</el-descriptions-item>
            <el-descriptions-item label="教师">{{ detail.teacherName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="系部初审人">{{ detail.deptAuditBy || '—' }}</el-descriptions-item>
            <el-descriptions-item label="系部初审时间">{{ formatDateTimeText(detail.deptAuditTime) }}</el-descriptions-item>
            <el-descriptions-item label="系部意见" :span="2">{{ detail.deptComment || '—' }}</el-descriptions-item>
            <el-descriptions-item label="教务复审人">{{ detail.academicAuditBy || '—' }}</el-descriptions-item>
            <el-descriptions-item label="教务复审时间">{{ formatDateTimeText(detail.academicAuditTime) }}</el-descriptions-item>
            <el-descriptions-item label="教务意见" :span="2">{{ detail.academicComment || '—' }}</el-descriptions-item>
          </el-descriptions>

          <div class="drawer-actions">
            <el-button :icon="Download" @click="handleExportDetail">导出批次 CSV</el-button>
            <el-button
              v-if="detail.status === 'SUBMITTED'"
              type="primary"
              @click="handleApproveFromDetail('DEPT_APPROVED')"
            >
              系部初审通过
            </el-button>
            <el-button
              v-if="detail.status === 'DEPT_APPROVED'"
              type="primary"
              @click="handleApproveFromDetail('ACADEMIC_APPROVED')"
            >
              教务复审通过
            </el-button>
            <el-button
              v-if="detail.status === 'SUBMITTED' || detail.status === 'DEPT_APPROVED'"
              type="danger"
              plain
              @click="handleRejectFromDetail"
            >
              驳回
            </el-button>
          </div>

          <div class="drawer-section-title">成绩记录</div>
          <el-table :data="detail.records" size="small" border empty-text="暂无成绩记录">
            <el-table-column label="学号" prop="studentNo" width="120" />
            <el-table-column label="姓名" prop="studentName" width="100" />
            <el-table-column label="总评" width="90" align="right">
              <template #default="{ row }">{{ formatScore(row.totalScore) }}</template>
            </el-table-column>
            <el-table-column label="等级" width="90" align="center">
              <template #default="{ row }">{{ levelLabel(row.levelResult) }}</template>
            </el-table-column>
            <el-table-column label="绩点" width="80" align="right">
              <template #default="{ row }">{{ formatScore(row.gradePoint) }}</template>
            </el-table-column>
            <el-table-column label="是否通过" width="90" align="center">
              <template #default="{ row }">{{ passText(row.isPass) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="gradeStatusMeta(row.status).type" effect="light" size="small">
                  {{ gradeStatusMeta(row.status).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="备注" prop="remark" min-width="120" show-overflow-tooltip />
          </el-table>
        </template>
        <el-empty v-else description="未找到批次详情" :image-size="80" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, Refresh } from '@element-plus/icons-vue'
import {
  academicAuditBatch,
  deptAuditBatch,
  exportBatchCsv,
  fetchGradeBatchDetail,
  fetchGradeBatches,
  fetchGradeOptions,
  rejectBatch,
  type GradeBatchDetail,
  type GradeBatchRow,
  type GradeTermOption
} from '@/api/grades'
import {
  batchStatusMeta,
  formatDateTimeText,
  formatScore,
  gradeStatusMeta,
  levelLabel,
  passText
} from '@/utils/gradeLabels'
import { exportFilename, saveBlob } from '@/utils/download'

const statusOptions = [
  { value: '', label: '全部' },
  { value: 'SUBMITTED', label: '待系部初审' },
  { value: 'DEPT_APPROVED', label: '待教务复审' },
  { value: 'ACADEMIC_APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' }
]

const status = ref('')
const termId = ref('')
const terms = ref<GradeTermOption[]>([])
const batches = ref<GradeBatchRow[]>([])
const loading = ref(false)
const page = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<GradeBatchDetail | null>(null)

function termLabel(term: GradeTermOption): string {
  return term.termCode || `${term.academicYear} 第 ${term.termNo} 学期`
}

async function initialize(): Promise<void> {
  try {
    const options = await fetchGradeOptions()
    terms.value = options.terms
  } catch {
    terms.value = []
  }
  await loadBatches()
}

async function loadBatches(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchGradeBatches({
      status: status.value || undefined,
      termId: termId.value || undefined,
      pageNum: page.pageNum,
      pageSize: page.pageSize
    })
    batches.value = result.records
    page.total = Number(result.total) || 0
  } catch {
    batches.value = []
    page.total = 0
  } finally {
    loading.value = false
  }
}

async function handleStatusChange(): Promise<void> {
  page.pageNum = 1
  await loadBatches()
}

async function handleSearch(): Promise<void> {
  page.pageNum = 1
  await loadBatches()
}

function handleSizeChange(): void {
  page.pageNum = 1
  void loadBatches()
}

async function promptComment(title: string, message: string): Promise<string | null> {
  try {
    const { value } = await ElMessageBox.prompt(message, title, {
      confirmButtonText: '通过',
      cancelButtonText: '取消',
      inputPlaceholder: '可填写审核意见（选填）'
    })
    return value ?? ''
  } catch {
    return null
  }
}

async function handleApprove(row: GradeBatchRow): Promise<void> {
  const isDept = row.status === 'SUBMITTED'
  const comment = await promptComment(isDept ? '系部初审通过' : '教务复审通过', isDept ? '确认通过系部初审？' : '确认通过教务复审？通过后成绩将正式发布。')
  if (comment === null) return
  try {
    if (isDept) {
      await deptAuditBatch(row.id, comment || undefined)
      ElMessage.success('系部初审已通过，批次进入教务复审')
    } else {
      await academicAuditBatch(row.id, comment || undefined)
      ElMessage.success('教务复审已通过，成绩已发布')
    }
    await loadBatches()
  } catch {
    // 错误信息已由 http 层提示。
  }
}

async function handleReject(row: GradeBatchRow): Promise<void> {
  if (!(await rejectWithPrompt(row))) return
  await loadBatches()
}

async function rejectWithPrompt(row: GradeBatchRow): Promise<boolean> {
  try {
    const { value } = await ElMessageBox.prompt('驳回原因', `驳回批次 ${row.batchNo}`, {
      confirmButtonText: '确认驳回',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputPlaceholder: '请填写驳回原因，教师将收到该说明',
      inputValidator: (input: string) => (input && input.trim().length > 0 ? true : '请填写驳回原因')
    })
    await rejectBatch(row.id, value.trim())
    ElMessage.success('批次已驳回，成绩退回教师修改')
    return true
  } catch {
    return false
  }
}

async function openDetail(row: GradeBatchRow): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchGradeBatchDetail(row.id)
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    detailLoading.value = false
  }
}

async function handleApproveFromDetail(target: 'DEPT_APPROVED' | 'ACADEMIC_APPROVED'): Promise<void> {
  const current = detail.value
  if (!current) return
  const isDept = target === 'DEPT_APPROVED'
  const comment = await promptComment(isDept ? '系部初审通过' : '教务复审通过', isDept ? '确认通过系部初审？' : '确认通过教务复审？通过后成绩将正式发布。')
  if (comment === null) return
  try {
    if (isDept) {
      await deptAuditBatch(current.id, comment || undefined)
      ElMessage.success('系部初审已通过')
    } else {
      await academicAuditBatch(current.id, comment || undefined)
      ElMessage.success('教务复审已通过，成绩已发布')
    }
    detailVisible.value = false
    await loadBatches()
  } catch {
    // 错误信息已由 http 层提示。
  }
}

async function handleRejectFromDetail(): Promise<void> {
  const current = detail.value
  if (!current) return
  if (!(await rejectWithPrompt({ ...current, batchNo: current.batchNo || current.id }))) return
  detailVisible.value = false
  await loadBatches()
}

async function handleExport(row: GradeBatchRow): Promise<void> {
  try {
    const blob = await exportBatchCsv(row.id)
    saveBlob(blob, exportFilename(`成绩批次_${row.batchNo || row.id}`, 'csv'))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '导出失败')
  }
}

async function handleExportDetail(): Promise<void> {
  const current = detail.value
  if (!current) return
  try {
    const blob = await exportBatchCsv(current.id)
    saveBlob(blob, exportFilename(`成绩批次_${current.batchNo || current.id}`, 'csv'))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '导出失败')
  }
}

onMounted(initialize)
</script>

<style scoped>
.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.filters {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.filters-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.term-filter {
  width: 200px;
}

.status-tabs :deep(.el-radio-button__inner) {
  border-radius: 10px;
  margin-right: 6px;
  border: 1px solid var(--jwc-border);
  box-shadow: none;
}

.data-table {
  width: 100%;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.detail-body {
  min-height: 180px;
}

.drawer-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 16px;
}

.drawer-section-title {
  margin: 20px 0 10px;
  color: var(--jwc-ink);
  font-size: 14px;
  font-weight: 600;
}
</style>