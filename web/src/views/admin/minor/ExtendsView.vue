<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">微专业与辅修 · 延长审批</h2>
        <p class="page-subtitle">
          审批学生提交的延长修读申请；通过后系统更新学生最长学习年限截止日期。
        </p>
      </div>
    </header>

    <div class="summary-grid">
      <div class="summary-item">
        <span class="label">申请总数</span>
        <span class="value primary">{{ page.total }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页待审批</span>
        <span class="value">{{ summary.pending }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页已通过</span>
        <span class="value success">{{ summary.approved }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页已驳回</span>
        <span class="value danger-value">{{ summary.rejected }}</span>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="filters.status" class="filter" placeholder="审批状态" clearable>
          <el-option
            v-for="item in MINOR_EXTEND_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-input
          v-model="filters.keyword"
          class="keyword"
          placeholder="申请单号 / 学号 / 姓名"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无延长申请">
        <el-table-column prop="applyNo" label="申请单号" width="150" show-overflow-tooltip />
        <el-table-column label="学生" width="120">
          <template #default="{ row }">
            <div class="cell-title">{{ row.studentName || '-' }}</div>
            <div class="cell-sub">{{ row.studentNo || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="当前截止日期" width="120" align="center">
          <template #default="{ row }">{{ row.currentMaxEndDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="申请延长至" width="120" align="center">
          <template #default="{ row }">
            <span class="cell-title">{{ row.requestedEndDate || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="申请理由" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.reason || '-' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="140">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="minorExtendStatus(row.status).type" effect="light" size="small">
              {{ minorExtendStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.status === 'PENDING'"
              link
              type="success"
              @click="approveRow(row)"
            >
              通过
            </el-button>
            <el-button v-if="row.status === 'PENDING'" link type="danger" @click="rejectRow(row)">
              驳回
            </el-button>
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
          @current-change="load"
          @size-change="handleSearch"
        />
      </div>
    </el-card>

    <el-dialog v-model="detailVisible" title="延长申请详情" width="680px" destroy-on-close>
      <el-descriptions v-if="detail" :column="2" border>
        <el-descriptions-item label="申请单号">{{ detail.applyNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审批状态">
          <el-tag :type="minorExtendStatus(detail.status).type" effect="light" size="small">
            {{ minorExtendStatus(detail.status).label }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="学号">{{ detail.studentNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ detail.studentName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="当前截止日期">
          {{ detail.currentMaxEndDate || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="申请延长至">
          {{ detail.requestedEndDate || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="提交时间">
          {{ formatDateTime(detail.applyTime) || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="完成时间">
          {{ formatDateTime(detail.finishTime) || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="申请理由" :span="2">
          {{ detail.reason || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="审批意见" :span="2">
          {{ detail.remark || '-' }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <template v-if="detail?.status === 'PENDING'">
          <el-button type="danger" plain @click="rejectRow(detail)">驳回</el-button>
          <el-button type="success" @click="approveRow(detail)">通过</el-button>
        </template>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  approveMinorExtend,
  fetchAdminMinorExtends,
  fetchMinorExtendDetail,
  rejectMinorExtend
} from '@/api/minor'
import type { MinorExtendRow } from '@/api/minor'
import { formatDateTime } from '@/utils/teachingLabels'
import { MINOR_EXTEND_STATUS_OPTIONS, minorExtendStatus } from '@/utils/minorLabels'

defineOptions({ name: 'AdminMinorExtendsView' })

const loading = ref(false)
const rows = ref<MinorExtendRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const filters = reactive({ status: '', keyword: '' })

const detailVisible = ref(false)
const detail = ref<MinorExtendRow | null>(null)

const summary = computed(() => ({
  pending: rows.value.filter((item) => item.status === 'PENDING').length,
  approved: rows.value.filter((item) => item.status === 'APPROVED').length,
  rejected: rows.value.filter((item) => item.status === 'REJECTED').length
}))

async function load() {
  loading.value = true
  try {
    const data = await fetchAdminMinorExtends({
      pageNum: page.pageNum,
      pageSize: page.pageSize,
      status: filters.status || undefined,
      keyword: filters.keyword || undefined
    })
    rows.value = data.records
    page.total = Number(data.total) || 0
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.pageNum = 1
  void load()
}

function handleReset() {
  filters.status = ''
  filters.keyword = ''
  page.pageNum = 1
  void load()
}

async function openDetail(row: MinorExtendRow) {
  detail.value = row
  detailVisible.value = true
  try {
    detail.value = await fetchMinorExtendDetail(row.id)
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function approveRow(row: MinorExtendRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定通过「${row.studentName || '-'}」的延长申请吗？通过后其最长学习年限截止日期将更新为 ${row.requestedEndDate}。`,
    '通过延长申请',
    { type: 'warning', confirmButtonText: '通过', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await approveMinorExtend(row.id)
    ElMessage.success('延长申请已通过')
    detailVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function rejectRow(row: MinorExtendRow) {
  const result = await ElMessageBox.prompt('请填写驳回原因（选填，将记录到审批意见中）。', '驳回延长申请', {
    type: 'warning',
    confirmButtonText: '驳回',
    cancelButtonText: '取消',
    inputPlaceholder: '驳回原因（选填）'
  }).catch(() => null)
  if (!result) return

  try {
    await rejectMinorExtend(row.id, result.value.trim() || undefined)
    ElMessage.success('延长申请已驳回')
    detailVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

onMounted(() => {
  void load()
})
</script>

<style scoped>
.panel {
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
  box-shadow: var(--jwc-shadow);
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.keyword {
  width: 260px;
}

.filter {
  width: 150px;
}

.cell-title {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
  line-height: 1.6;
}

.danger-value {
  color: #ef4444;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>