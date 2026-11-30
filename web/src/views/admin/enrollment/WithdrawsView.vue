<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">退选审批</h2>
        <p class="page-subtitle">审批学生提交的退选申请，通过后释放教学班名额；驳回需填写原因。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" plain :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="filter.status" placeholder="申请状态" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in WITHDRAW_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select
          v-model="filter.roundId"
          placeholder="选课轮次"
          clearable
          filterable
          class="round-filter"
          @change="applyFilters"
        >
          <el-option v-for="item in roundOptions" :key="item.id" :label="item.roundName || item.roundCode" :value="item.id" />
        </el-select>
        <el-input
          v-model="filter.keyword"
          class="keyword"
          placeholder="学号 / 姓名 / 课程"
          clearable
          @keyup.enter="applyFilters"
        />
        <el-button type="primary" plain @click="applyFilters">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="申请单" min-width="150">
          <template #default="{ row }">
            <div class="cell-title">{{ row.applyNo || row.id }}</div>
            <div class="cell-sub">{{ row.roundName || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="学生" min-width="150">
          <template #default="{ row }">
            <div>{{ row.studentName || '—' }}</div>
            <div class="cell-sub">{{ row.studentNo }}<span v-if="row.className"> · {{ row.className }}</span></div>
          </template>
        </el-table-column>
        <el-table-column label="课程/教学班" min-width="170">
          <template #default="{ row }">
            <div>{{ row.courseName || '—' }}</div>
            <div class="cell-sub">{{ row.classCode || row.classId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="退选原因" prop="reason" min-width="200">
          <template #default="{ row }">
            <span class="reason-text">{{ row.reason || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" prop="applyTime" min-width="160">
          <template #default="{ row }">{{ row.applyTime || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="withdrawStatusMeta(row.status).tag" effect="light">
              {{ withdrawStatusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="审批信息" min-width="170">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING'">
              <span class="muted">待审批</span>
            </template>
            <template v-else>
              <div>{{ row.auditorName || '—' }} · {{ row.auditTime || '—' }}</div>
              <div v-if="row.rejectReason" class="cell-sub danger-text">驳回原因：{{ row.rejectReason }}</div>
            </template>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING'">
              <el-button link type="success" @click="approve(row)">通过</el-button>
              <el-button link type="danger" @click="reject(row)">驳回</el-button>
            </template>
            <span v-else class="muted">已处理</span>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && rows.length === 0" description="暂无退选申请" />

      <div class="pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          background
          layout="total, sizes, prev, pager, next"
          :total="Number(total)"
          :page-sizes="[10, 20, 50]"
          @current-change="load"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  WITHDRAW_STATUS_OPTIONS,
  auditWithdrawApply,
  fetchRounds,
  fetchWithdrawApplies,
  withdrawStatusMeta,
  type RoundRecord,
  type WithdrawApplyRecord
} from '@/api/enrollment'

const loading = ref(false)
const rows = ref<WithdrawApplyRecord[]>([])
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref('0')
const roundOptions = ref<RoundRecord[]>([])
const filter = reactive({ status: '', roundId: '', keyword: '' })

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchWithdrawApplies({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      status: filter.status || undefined,
      roundId: filter.roundId || undefined,
      keyword: filter.keyword.trim() || undefined
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function applyFilters(): void {
  pageNum.value = 1
  void load()
}

function resetFilters(): void {
  filter.status = ''
  filter.roundId = ''
  filter.keyword = ''
  applyFilters()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void load()
}

async function approve(row: WithdrawApplyRecord): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `确认通过「${row.studentName || row.studentNo}」对「${row.courseName || row.classCode}」的退选申请？通过后将释放教学班名额。`,
      '通过退选申请',
      { type: 'warning', confirmButtonText: '通过', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  await auditWithdrawApply(row.id, { approved: true })
  ElMessage.success('已通过退选申请')
  await load()
}

async function reject(row: WithdrawApplyRecord): Promise<void> {
  let reason = ''
  try {
    const result = await ElMessageBox.prompt('请填写驳回原因（将展示给学生）', '驳回退选申请', {
      type: 'warning',
      confirmButtonText: '驳回',
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputPlaceholder: '如：课程为必修课，不允许退选',
      inputValidator: (value: string) => (value && value.trim() ? true : '请填写驳回原因')
    })
    reason = result.value.trim()
  } catch {
    return
  }
  await auditWithdrawApply(row.id, { approved: false, rejectReason: reason })
  ElMessage.success('已驳回退选申请')
  await load()
}

onMounted(async () => {
  try {
    const page = await fetchRounds({ pageNum: 1, pageSize: 100 })
    roundOptions.value = page.records
  } catch {
    roundOptions.value = []
  }
  try {
    await load()
  } catch {
    // http.ts 已统一提示。
  }
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 34px;
}

.heading-actions {
  display: flex;
  gap: 10px;
}

.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.filters {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.filter {
  width: 170px;
}

.round-filter {
  width: 220px;
}

.keyword {
  width: 220px;
}

.cell-title {
  font-weight: 600;
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.reason-text {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.danger-text {
  color: #dc2626;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>