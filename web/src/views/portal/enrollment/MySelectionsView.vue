<template>
  <div class="page page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的选课</h2>
        <p class="page-subtitle">
          查看本学期已选、抽签中、候补与已退课程。退选需提交申请并经教务审批（P4-05 轻量审批）。
        </p>
      </div>
      <div class="heading-actions">
        <el-button :loading="loading || overviewLoading" @click="refreshAll">刷新</el-button>
      </div>
    </div>

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">已选课程</div>
        <div class="value primary">{{ selectedTotal }}</div>
      </div>
      <div class="summary-item">
        <div class="label">已选学分</div>
        <div class="value success">{{ selectedCredits }}</div>
      </div>
      <div class="summary-item">
        <div class="label">抽签中</div>
        <div class="value">{{ submittedTotal }}</div>
      </div>
      <div class="summary-item">
        <div class="label">候补中</div>
        <div class="value">{{ waitlistTotal }}</div>
      </div>
      <div class="summary-item">
        <div class="label">已退选</div>
        <div class="value">{{ withdrawnTotal }}</div>
      </div>
    </div>

    <el-alert
      class="tip"
      type="info"
      :closable="false"
      show-icon
      title="退选申请提交后进入教务审批队列，审批通过前课程仍在课表中；同一门课请勿重复提交退选申请。"
    />

    <div class="toolbar">
      <el-select v-model="termId" class="filter" placeholder="学期" @change="handleTermChange">
        <el-option label="本学期（默认）" value="" />
        <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-select v-model="status" class="filter" placeholder="全部状态" clearable @change="handleStatusChange">
        <el-option v-for="item in SELECTION_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-button @click="resetFilters">重置筛选</el-button>
      <span class="muted">共 {{ rows.length }} 条记录</span>
    </div>

    <el-card class="section-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>选课记录</span>
          <span class="muted">退选申请需教务审批，审批通过后课程从课表中移除</span>
        </div>
      </template>

      <el-table :data="rows" v-loading="loading" border stripe size="small" empty-text="暂无选课记录">
        <el-table-column label="课程" min-width="210">
          <template #default="{ row }">
            <div class="cell-main">{{ row.courseName }}</div>
            <div class="cell-sub">
              教学班 {{ row.classCode || '—' }}<span v-if="row.courseCode"> · {{ row.courseCode }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="teacherNames" label="教师" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.teacherNames || '—' }}</template>
        </el-table-column>
        <el-table-column prop="timeText" label="时间地点" min-width="190" show-overflow-tooltip>
          <template #default="{ row }">{{ row.timeText || '未安排' }}</template>
        </el-table-column>
        <el-table-column prop="credit" label="学分" width="80" align="center" />
        <el-table-column label="选课类型" width="110" align="center">
          <template #default="{ row }">{{ applyTypeMeta(row.applyType).label }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="selectionStatusMeta(row.status).tag" size="small" effect="plain">
              {{ selectionStatusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="志愿 / 候补" width="130" align="center">
          <template #default="{ row }">{{ selectionFlag(row) }}</template>
        </el-table-column>
        <el-table-column label="选课时间" width="170" align="center">
          <template #default="{ row }">{{ row.selectedTime || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.canWithdraw"
              link
              type="danger"
              :loading="withdrawingId === row.id"
              @click="handleWithdraw(row)"
            >
              退选
            </el-button>
            <span v-else class="muted">不可退选</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  SELECTION_STATUS_OPTIONS,
  applyTypeMeta,
  fetchSelections,
  selectionStatusMeta,
  submitWithdrawApply,
  type SelectionRecord
} from '@/api/enrollment'
import { fetchOptions, type BaseOption } from '@/api/base'

const termOptions = ref<BaseOption[]>([])
const termId = ref('')
const status = ref('')
const rows = ref<SelectionRecord[]>([])
const overview = ref<SelectionRecord[]>([])
const loading = ref(false)
const overviewLoading = ref(false)
const withdrawingId = ref('')

const selectedTotal = computed(() => overview.value.filter((item) => item.status === 'SELECTED').length)
const submittedTotal = computed(() => overview.value.filter((item) => item.status === 'SUBMITTED').length)
const waitlistTotal = computed(() => overview.value.filter((item) => item.status === 'WAITLIST').length)
const withdrawnTotal = computed(() => overview.value.filter((item) => item.status === 'WITHDRAWN').length)
const selectedCredits = computed(() => {
  const total = overview.value
    .filter((item) => item.status === 'SELECTED')
    .reduce((sum, item) => sum + Number(item.credit || 0), 0)
  return total.toFixed(1)
})

async function loadTerms(): Promise<void> {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
}

async function load(): Promise<void> {
  loading.value = true
  try {
    rows.value = await fetchSelections({
      termId: termId.value || undefined,
      status: status.value || undefined
    })
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function loadOverview(): Promise<void> {
  overviewLoading.value = true
  try {
    overview.value = await fetchSelections({ termId: termId.value || undefined })
  } catch {
    overview.value = []
  } finally {
    overviewLoading.value = false
  }
}

async function refreshAll(): Promise<void> {
  await Promise.all([load(), loadOverview()])
}

function handleTermChange(): void {
  void refreshAll()
}

function handleStatusChange(): void {
  void load()
}

function resetFilters(): void {
  termId.value = ''
  status.value = ''
  void refreshAll()
}

function selectionFlag(row: SelectionRecord): string {
  if (row.status === 'WAITLIST' && row.waitNo > 0) return `候补第 ${row.waitNo} 位`
  if (row.choiceNo > 0) return `第 ${row.choiceNo} 志愿`
  return '—'
}

async function handleWithdraw(row: SelectionRecord): Promise<void> {
  let reason = ''
  try {
    const result = await ElMessageBox.prompt(
      '退选申请提交后需教务审批（P4-05）。请填写退选原因，审批通过前课程仍保留在课表中。',
      '申请退选',
      {
        confirmButtonText: '提交申请',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputPlaceholder: '例如：与重修课程时间冲突 / 培养方案调整 / 学分已修满',
        inputValidator: (value: string) =>
          value && value.trim().length >= 2 ? true : '请填写至少 2 个字的退选原因',
        type: 'warning'
      }
    )
    reason = (result.value ?? '').trim()
  } catch {
    return
  }
  withdrawingId.value = row.id
  try {
    await submitWithdrawApply(row.id, { reason })
    ElMessage.success('退选申请已提交，请等待教务审批')
    await refreshAll()
  } catch {
    // 错误提示由 HTTP 拦截器统一处理
  } finally {
    withdrawingId.value = ''
  }
}

onMounted(() => {
  void (async () => {
    await loadTerms()
    await refreshAll()
  })()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  gap: 10px;
}

.tip {
  margin-bottom: 16px;
}

.filter {
  width: 190px;
}

.cell-main {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--jwc-muted);
}

@media (max-width: 900px) {
  .filter {
    width: 100%;
  }
}
</style>