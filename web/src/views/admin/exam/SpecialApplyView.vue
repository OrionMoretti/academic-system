<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">补缓考申请管理</h2>
        <p class="page-subtitle">集中查看学生补考、缓考申请，完成单条审核、批量审核与待审统计。</p>
      </div>
      <div class="heading-actions">
        <el-button :icon="Refresh" :loading="statLoading" @click="loadStatistics">刷新统计</el-button>
      </div>
    </div>

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">补考待审核</div>
        <div class="value primary">{{ statistics?.makeupPending ?? '—' }}</div>
      </div>
      <div class="summary-item">
        <div class="label">缓考待审核</div>
        <div class="value warning">{{ statistics?.delayPending ?? '—' }}</div>
      </div>
      <div class="summary-item">
        <div class="label">当前筛选申请数</div>
        <div class="value">{{ page.total }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-radio-group v-model="query.applyType" @change="handleSearch">
          <el-radio-button value="">全部类型</el-radio-button>
          <el-radio-button value="MAKEUP">补考</el-radio-button>
          <el-radio-button value="DELAY">缓考</el-radio-button>
        </el-radio-group>
        <el-select v-model="query.status" placeholder="全部状态" class="filter" clearable @change="handleSearch">
          <el-option v-for="option in SPECIAL_STATUS_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="申请编号 / 学号 / 姓名 / 课程"
          class="filter filter-wide"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
        <el-button type="success" plain :disabled="selectedRows.length === 0" @click="openBatchAudit('APPROVE')">
          批量通过
        </el-button>
        <el-button type="danger" plain :disabled="selectedRows.length === 0" @click="openBatchAudit('REJECT')">
          批量驳回
        </el-button>
      </div>

      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="rows"
        stripe
        class="data-table"
        empty-text="暂无补缓考申请"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="48" :selectable="isSelectable" />
        <el-table-column prop="applyNo" label="申请编号" min-width="160" show-overflow-tooltip />
        <el-table-column label="学生" min-width="150">
          <template #default="{ row }">
            <div>{{ row.studentName }}</div>
            <div class="muted">{{ row.studentNo }}</div>
          </template>
        </el-table-column>
        <el-table-column label="教学班 / 课程" min-width="190" show-overflow-tooltip>
          <template #default="{ row }">
            <div>{{ row.courseName }}</div>
            <div class="muted">{{ row.classCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="row.applyType === 'MAKEUP' ? 'primary' : 'warning'" effect="plain" size="small">
              {{ specialTypeLabel(row.applyType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="缓考考试" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.examName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="申请原因" min-width="180" show-overflow-tooltip />
        <el-table-column label="申请时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="specialStatusTagType(row.status)" effect="light" size="small">
              {{ specialStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="审核意见" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.auditComment || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <template v-if="row.status === 'PENDING'">
              <el-button link type="success" @click="openAudit(row, 'APPROVE')">通过</el-button>
              <el-button link type="danger" @click="openAudit(row, 'REJECT')">驳回</el-button>
            </template>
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
          @current-change="loadApplies"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 申请详情抽屉 -->
    <el-drawer v-model="detailVisible" title="补缓考申请详情" size="640px" destroy-on-close>
      <div v-loading="detailLoading">
        <el-descriptions v-if="detail" :column="2" border size="small">
          <el-descriptions-item label="申请编号">{{ detail.applyNo }}</el-descriptions-item>
          <el-descriptions-item label="申请类型">{{ specialTypeLabel(detail.applyType) }}</el-descriptions-item>
          <el-descriptions-item label="学号">{{ detail.studentNo }}</el-descriptions-item>
          <el-descriptions-item label="姓名">{{ detail.studentName }}</el-descriptions-item>
          <el-descriptions-item label="教学班">{{ detail.classCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="课程">{{ detail.courseName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="缓考考试">{{ detail.examName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="specialStatusTagType(detail.status)" effect="light" size="small">
              {{ specialStatusLabel(detail.status) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ formatDateTime(detail.applyTime) }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ formatDateTime(detail.auditTime) }}</el-descriptions-item>
          <el-descriptions-item label="申请原因" :span="2">{{ detail.reason || '-' }}</el-descriptions-item>
          <el-descriptions-item label="审核意见" :span="2">{{ detail.auditComment || '-' }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ detail.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
        <el-empty v-else-if="!detailLoading" description="暂无申请详情" :image-size="80" />
      </div>
    </el-drawer>

    <!-- 审核弹窗（单条 / 批量共用） -->
    <el-dialog
      v-model="auditVisible"
      :title="auditMode === 'batch' ? '批量审核补缓考申请' : '审核补缓考申请'"
      width="560px"
      destroy-on-close
    >
      <div v-if="auditMode === 'single' && auditRow" class="audit-summary">
        <div>{{ auditRow.studentName }}（{{ auditRow.studentNo }}）· {{ auditRow.courseName }}</div>
        <div class="muted">
          {{ specialTypeLabel(auditRow.applyType) }}申请 · {{ auditRow.applyNo }}
        </div>
      </div>
      <div v-else class="audit-summary">
        <div>本次将批量审核 {{ auditingIds.length }} 条申请</div>
        <div class="muted">批量审核只处理已选中的「待审核」申请</div>
      </div>
      <el-form label-width="90px">
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.decision">
            <el-radio value="APPROVE">通过</el-radio>
            <el-radio value="REJECT">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input
            v-model="auditForm.comment"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="驳回时必须填写原因，通过时可选填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="auditing" @click="submitAudit">提交审核</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
/**
 * 管理端 - 补缓考申请管理。
 * 支持按申请类型 / 状态 / 关键字分页查询，查看详情，单条或批量审核，并展示待审统计。
 */
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, type TableInstance } from 'element-plus'
import { Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'
import {
  auditSpecialApply,
  batchAuditSpecialApplies,
  fetchSpecialApplyDetail,
  fetchSpecialApplies,
  fetchSpecialStatistics,
  SPECIAL_STATUS_LABELS,
  SPECIAL_TYPE_LABELS,
  type SpecialApplyDetail,
  type SpecialApplyRow,
  type SpecialApplyStatus,
  type SpecialApplyType,
  type SpecialStatistics
} from '@/api/exams'

/** 申请状态下拉选项 */
const SPECIAL_STATUS_OPTIONS: Array<{ value: SpecialApplyStatus; label: string }> = [
  { value: 'PENDING', label: SPECIAL_STATUS_LABELS.PENDING },
  { value: 'APPROVED', label: SPECIAL_STATUS_LABELS.APPROVED },
  { value: 'REJECTED', label: SPECIAL_STATUS_LABELS.REJECTED },
  { value: 'WITHDRAWN', label: SPECIAL_STATUS_LABELS.WITHDRAWN }
]

const tableRef = ref<TableInstance>()
const loading = ref(false)
const rows = ref<SpecialApplyRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 10, total: 0 })
const query = reactive({ applyType: '', status: '', keyword: '' })
const selectedRows = ref<SpecialApplyRow[]>([])
const statistics = ref<SpecialStatistics | null>(null)
const statLoading = ref(false)

/* ------------------------------ 详情抽屉 ------------------------------ */
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<SpecialApplyDetail | null>(null)

/* ------------------------------ 审核弹窗 ------------------------------ */
const auditVisible = ref(false)
const auditing = ref(false)
const auditMode = ref<'single' | 'batch'>('single')
const auditRow = ref<SpecialApplyRow | null>(null)
const auditingIds = ref<string[]>([])
const auditForm = reactive<{ decision: 'APPROVE' | 'REJECT'; comment: string }>({
  decision: 'APPROVE',
  comment: ''
})

/** 申请类型中文 */
function specialTypeLabel(value: string): string {
  return SPECIAL_TYPE_LABELS[value as SpecialApplyType] || value || '-'
}

/** 申请状态中文 */
function specialStatusLabel(value: string): string {
  return SPECIAL_STATUS_LABELS[value as SpecialApplyStatus] || value || '-'
}

/** 状态标签颜色 */
function specialStatusTagType(value: string): '' | 'success' | 'warning' | 'info' | 'danger' {
  if (value === 'APPROVED') return 'success'
  if (value === 'PENDING') return 'warning'
  if (value === 'REJECTED') return 'danger'
  return 'info'
}

/** 时间只展示到分钟 */
function formatDateTime(value: string): string {
  if (!value) return '-'
  return value.length > 16 ? value.slice(0, 16) : value
}

/** 只有待审核的申请可以勾选批量审核 */
function isSelectable(row: SpecialApplyRow): boolean {
  return row.status === 'PENDING'
}

/** 表格勾选变化 */
function handleSelectionChange(selection: SpecialApplyRow[]): void {
  selectedRows.value = selection
}

/** 加载统计卡片 */
async function loadStatistics(): Promise<void> {
  statLoading.value = true
  try {
    statistics.value = await fetchSpecialStatistics()
  } catch {
    statistics.value = null
  } finally {
    statLoading.value = false
  }
}

/** 加载申请分页 */
async function loadApplies(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchSpecialApplies({
      applyType: query.applyType || undefined,
      status: query.status || undefined,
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
  await loadApplies()
}

/** 重置筛选 */
async function handleReset(): Promise<void> {
  query.applyType = ''
  query.status = ''
  query.keyword = ''
  page.pageNum = 1
  tableRef.value?.clearSelection()
  await loadApplies()
}

/** 分页大小变化 */
async function handleSizeChange(): Promise<void> {
  page.pageNum = 1
  await loadApplies()
}

/** 打开详情抽屉 */
async function openDetail(row: SpecialApplyRow): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchSpecialApplyDetail(row.id)
  } catch {
    detail.value = null
  } finally {
    detailLoading.value = false
  }
}

/** 打开单条审核弹窗 */
function openAudit(row: SpecialApplyRow, decision: 'APPROVE' | 'REJECT'): void {
  auditMode.value = 'single'
  auditRow.value = row
  auditingIds.value = [row.id]
  auditForm.decision = decision
  auditForm.comment = ''
  auditVisible.value = true
}

/** 打开批量审核弹窗 */
function openBatchAudit(decision: 'APPROVE' | 'REJECT'): void {
  const pendingRows = selectedRows.value.filter((row) => row.status === 'PENDING')
  if (pendingRows.length === 0) {
    ElMessage.warning('请先勾选待审核的补缓考申请')
    return
  }
  auditMode.value = 'batch'
  auditRow.value = null
  auditingIds.value = pendingRows.map((row) => row.id)
  auditForm.decision = decision
  auditForm.comment = ''
  auditVisible.value = true
}

/** 提交审核 */
async function submitAudit(): Promise<void> {
  const comment = auditForm.comment.trim()
  if (auditForm.decision === 'REJECT' && !comment) {
    ElMessage.warning('驳回申请时必须填写审核意见')
    return
  }
  auditing.value = true
  try {
    if (auditMode.value === 'batch') {
      await batchAuditSpecialApplies(auditingIds.value, auditForm.decision, comment)
      ElMessage.success(`批量审核完成，共处理 ${auditingIds.value.length} 条申请`)
    } else if (auditRow.value) {
      await auditSpecialApply(auditRow.value.id, { decision: auditForm.decision, comment })
      ElMessage.success(auditForm.decision === 'APPROVE' ? '申请已通过' : '申请已驳回')
    }
    auditVisible.value = false
    tableRef.value?.clearSelection()
    await Promise.all([loadApplies(), loadStatistics()])
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    auditing.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadApplies(), loadStatistics()])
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
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.filter {
  width: 150px;
}

.filter-wide {
  width: 240px;
}

.data-table {
  width: 100%;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.audit-summary {
  margin-bottom: 16px;
  padding: 12px 16px;
  border-radius: 12px;
  background: linear-gradient(120deg, rgba(47, 107, 255, 0.08), rgba(20, 184, 212, 0.08));
  color: var(--jwc-ink);
  font-weight: 600;
}

.value.warning {
  color: #d97706;
}

@media (max-width: 900px) {
  .filter,
  .filter-wide {
    width: 100%;
  }
}
</style>