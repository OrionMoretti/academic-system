<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">微专业与辅修 · 申请审核</h2>
        <p class="page-subtitle">
          审核学生提交的辅修 / 微专业申请；通过后学生可进入项目选课并查看学分进度。
        </p>
      </div>
    </header>

    <div class="summary-grid">
      <div class="summary-item">
        <span class="label">项目总数</span>
        <span class="value primary">{{ stats.programCount }}</span>
      </div>
      <div class="summary-item">
        <span class="label">已发布项目</span>
        <span class="value success">{{ stats.publishedCount }}</span>
      </div>
      <div class="summary-item">
        <span class="label">申请总数</span>
        <span class="value">{{ stats.applyCount }}</span>
      </div>
      <div class="summary-item">
        <span class="label">已通过申请</span>
        <span class="value success">{{ stats.approvedCount }}</span>
      </div>
      <div class="summary-item">
        <span class="label">辅修选课记录</span>
        <span class="value muted-value">{{ stats.selectionCount }}</span>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select
          v-model="filters.programId"
          class="program-filter"
          placeholder="全部项目"
          clearable
          filterable
        >
          <el-option
            v-for="item in programOptions"
            :key="item.id"
            :label="item.programName"
            :value="item.id"
          />
        </el-select>
        <el-select v-model="filters.status" class="filter" placeholder="审核状态" clearable>
          <el-option
            v-for="item in MINOR_APPLY_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-input
          v-model="filters.keyword"
          class="keyword"
          placeholder="申请单号 / 学号 / 姓名 / 项目名称"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无申请记录">
        <el-table-column prop="applyNo" label="申请单号" width="150" show-overflow-tooltip />
        <el-table-column label="学生" width="140">
          <template #default="{ row }">
            <div class="cell-title">{{ row.studentName || '-' }}</div>
            <div class="cell-sub">{{ row.studentNo || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="申请项目" min-width="190">
          <template #default="{ row }">
            <div class="cell-title">{{ row.programName || '-' }}</div>
            <div class="cell-sub">
              <el-tag :type="minorProgramType(row.programType).type" effect="plain" size="small">
                {{ minorProgramType(row.programType).label }}
              </el-tag>
              <span class="inline-gap">要求 {{ row.requiredCredits || '-' }} 学分</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="GPA（当前 / 门槛）" width="135" align="center">
          <template #default="{ row }">
            <span class="cell-title">{{ row.gpaSnapshot || '-' }}</span>
            <span class="cell-sub"> / {{ row.gpaThreshold || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="145">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="minorApplyStatus(row.status).type" effect="light" size="small">
              {{ minorApplyStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190">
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

    <el-dialog v-model="detailVisible" title="申请详情" width="720px" destroy-on-close>
      <el-descriptions v-if="detail" :column="2" border>
        <el-descriptions-item label="申请单号">{{ detail.applyNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="申请状态">
          <el-tag :type="minorApplyStatus(detail.status).type" effect="light" size="small">
            {{ minorApplyStatus(detail.status).label }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="学号">{{ detail.studentNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ detail.studentName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="申请项目">{{ detail.programName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="项目类型">
          {{ minorProgramType(detail.programType).label }}
        </el-descriptions-item>
        <el-descriptions-item label="要求学分">
          {{ detail.requiredCredits || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="GPA 门槛">{{ detail.gpaThreshold || '-' }}</el-descriptions-item>
        <el-descriptions-item label="申请时 GPA">
          {{ detail.gpaSnapshot || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="提交时间">
          {{ formatDateTime(detail.applyTime) || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="完成时间">
          {{ formatDateTime(detail.finishTime) || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="申请备注">{{ detail.remark || '-' }}</el-descriptions-item>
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  approveMinorApplication,
  fetchAdminMinorApplications,
  fetchMinorApplicationDetail,
  fetchMinorApplicationStats,
  fetchMinorProgramOptions,
  rejectMinorApplication
} from '@/api/minor'
import type {
  MinorApplyRow,
  MinorApplyStats,
  MinorProgramOption
} from '@/api/minor'
import { formatDateTime } from '@/utils/teachingLabels'
import {
  MINOR_APPLY_STATUS_OPTIONS,
  minorApplyStatus,
  minorProgramType
} from '@/utils/minorLabels'

defineOptions({ name: 'AdminMinorApplicationsView' })

const loading = ref(false)
const rows = ref<MinorApplyRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const filters = reactive({ programId: '', status: '', keyword: '' })

const stats = reactive<MinorApplyStats>({
  programCount: 0,
  publishedCount: 0,
  applyCount: 0,
  approvedCount: 0,
  selectionCount: 0
})

const programOptions = ref<MinorProgramOption[]>([])

const detailVisible = ref(false)
const detail = ref<MinorApplyRow | null>(null)

async function load() {
  loading.value = true
  try {
    const data = await fetchAdminMinorApplications({
      pageNum: page.pageNum,
      pageSize: page.pageSize,
      programId: filters.programId || undefined,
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

async function loadStats() {
  try {
    const data = await fetchMinorApplicationStats()
    Object.assign(stats, data)
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function loadProgramOptions() {
  try {
    programOptions.value = await fetchMinorProgramOptions()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

function handleSearch() {
  page.pageNum = 1
  void load()
}

function handleReset() {
  filters.programId = ''
  filters.status = ''
  filters.keyword = ''
  page.pageNum = 1
  void load()
}

async function openDetail(row: MinorApplyRow) {
  detail.value = row
  detailVisible.value = true
  try {
    detail.value = await fetchMinorApplicationDetail(row.id)
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function approveRow(row: MinorApplyRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定通过「${row.studentName || '-'}」的「${row.programName || '辅修项目'}」申请吗？通过后学生可进入项目选课。`,
    '审核通过',
    { type: 'warning', confirmButtonText: '通过', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await approveMinorApplication(row.id)
    ElMessage.success('申请已通过')
    detailVisible.value = false
    await Promise.all([load(), loadStats()])
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function rejectRow(row: MinorApplyRow) {
  const result = await ElMessageBox.prompt(
    `请填写驳回「${row.studentName || '-'}」申请的原因，将记录到审核意见中。`,
    '驳回申请',
    {
      type: 'warning',
      confirmButtonText: '驳回',
      cancelButtonText: '取消',
      inputPlaceholder: '驳回原因（必填）',
      inputValidator: (value: string) => (value && value.trim() ? true : '请填写驳回原因')
    }
  ).catch(() => null)
  if (!result) return

  try {
    await rejectMinorApplication(row.id, result.value.trim())
    ElMessage.success('申请已驳回')
    detailVisible.value = false
    await Promise.all([load(), loadStats()])
  } catch {
    // 错误提示由 http 层统一处理
  }
}

onMounted(() => {
  void Promise.all([load(), loadStats(), loadProgramOptions()])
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

.program-filter {
  width: 220px;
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

.inline-gap {
  margin-left: 8px;
}

.muted-value {
  color: var(--jwc-muted);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>