<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">抽签管理</h2>
        <p class="page-subtitle">面向抽签（LOTTERY）轮次，查看志愿与结果统计，执行开奖并跟踪中签/候补结果。</p>
      </div>
      <div class="heading-actions">
        <el-button
          type="warning"
          :disabled="!roundId || !canRunLottery"
          :loading="running"
          @click="handleRunLottery"
        >
          执行开奖
        </el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="termId" placeholder="学期" clearable class="filter" @change="onTermChange">
          <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="roundId" placeholder="抽签轮次" class="round-filter" @change="loadAll">
          <el-option v-for="item in roundOptions" :key="item.id" :label="roundLabel(item)" :value="item.id" />
        </el-select>
        <el-select v-model="classId" placeholder="教学班" clearable class="round-filter" @change="loadResults">
          <el-option
            v-for="item in stats.classes"
            :key="item.classId"
            :label="`${item.classCode || item.classId} · ${item.courseName}`"
            :value="item.classId"
          />
        </el-select>
        <el-button type="primary" plain :loading="loading" @click="loadAll">刷新</el-button>
      </div>

      <el-empty v-if="!roundId && !loading" description="请选择抽签轮次" />
      <template v-else>
        <el-alert
          v-if="currentRound && !canRunLottery"
          class="lottery-alert"
          :type="currentRound.status === 'CLOSED' ? 'info' : 'warning'"
          :closable="false"
          show-icon
          :title="
            currentRound.status === 'CLOSED'
              ? '该轮次已关闭，仅可查看结果。'
              : '仅已发布 / 进行中的抽签轮次可执行开奖。'
          "
        />

        <div class="summary-grid">
          <div class="summary-item">
            <div class="label">志愿/申请数</div>
            <div class="value">{{ stats.applyCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">教学班已选人数</div>
            <div class="value success">{{ stats.selectedCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">候补人数</div>
            <div class="value primary">{{ stats.waitlistCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">开放教学班</div>
            <div class="value">{{ stats.classCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">总容量</div>
            <div class="value">{{ stats.totalCapacity }}</div>
          </div>
          <div class="summary-item">
            <div class="label">剩余名额</div>
            <div class="value">{{ stats.available }}</div>
          </div>
        </div>

        <el-table v-loading="loading" :data="pagedResults" stripe>
          <el-table-column label="学生" min-width="170">
            <template #default="{ row }">
              <div class="cell-title">{{ row.studentName || '—' }}</div>
              <div class="cell-sub">{{ row.studentNo }}</div>
            </template>
          </el-table-column>
          <el-table-column label="教学班" min-width="170">
            <template #default="{ row }">
              <div>{{ row.classCode || row.classId }}</div>
              <div class="cell-sub">{{ row.courseName }}</div>
            </template>
          </el-table-column>
          <el-table-column label="志愿序号" prop="choiceNo" width="100" align="center" />
          <el-table-column label="结果" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="resultMeta(row.resultStatus).tag" effect="light">
                {{ resultMeta(row.resultStatus).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="候补序号" width="100" align="center">
            <template #default="{ row }">{{ row.waitNo || '—' }}</template>
          </el-table-column>
          <el-table-column label="随机号" prop="randomNo" min-width="130">
            <template #default="{ row }">{{ row.randomNo || '—' }}</template>
          </el-table-column>
          <el-table-column label="批次" prop="drawBatchNo" min-width="130">
            <template #default="{ row }">{{ row.drawBatchNo || '—' }}</template>
          </el-table-column>
          <el-table-column label="时间" min-width="160">
            <template #default="{ row }">{{ row.createdAt || '—' }}</template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!loading && pagedResults.length === 0" description="暂无抽签结果，执行开奖后生成" />

        <div class="pager">
          <el-pagination
            v-model:current-page="resultPage"
            v-model:page-size="resultPageSize"
            background
            layout="total, sizes, prev, pager, next"
            :total="filteredResults.length"
            :page-sizes="[10, 20, 50]"
          />
        </div>
      </template>
    </el-card>

    <el-dialog v-model="resultVisible" title="开奖结果" width="460px">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="批次号">{{ lastRun?.drawBatchNo || '—' }}</el-descriptions-item>
        <el-descriptions-item label="参与人数">{{ lastRun?.totalCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="中签人数">{{ lastRun?.selectedCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="候补人数">{{ lastRun?.waitlistCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="失效志愿">{{ lastRun?.invalidCount ?? 0 }}</el-descriptions-item>
      </el-descriptions>
      <p class="muted dialog-hint">{{ lastRun?.message || '开奖完成，结果已写入抽签结果表。' }}</p>
      <template #footer>
        <el-button type="primary" @click="resultVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  fetchLotteryResults,
  fetchRoundStatistics,
  fetchRounds,
  roundStatusMeta,
  runLottery,
  type LotteryResultRecord,
  type LotteryRunResult,
  type RoundRecord,
  type RoundStatistics,
  type TagType
} from '@/api/enrollment'
import { fetchOptions, type BaseOption } from '@/api/base'

const loading = ref(false)
const running = ref(false)
const termOptions = ref<BaseOption[]>([])
const termId = ref('')
const roundOptions = ref<RoundRecord[]>([])
const roundId = ref('')
const classId = ref('')
const stats = reactive<RoundStatistics>(emptyStats())
const results = ref<LotteryResultRecord[]>([])
const resultPage = ref(1)
const resultPageSize = ref(20)
const resultVisible = ref(false)
const lastRun = ref<LotteryRunResult | null>(null)

function emptyStats(): RoundStatistics {
  return {
    roundId: '',
    roundName: '',
    roundStatus: '',
    mode: '',
    classCount: 0,
    totalCapacity: 0,
    selectedCount: 0,
    available: 0,
    applyCount: 0,
    waitlistCount: 0,
    classes: []
  }
}

const currentRound = computed(() => roundOptions.value.find((item) => item.id === roundId.value) ?? null)
const canRunLottery = computed(() => {
  const status = currentRound.value?.status
  return status === 'PUBLISHED' || status === 'RUNNING'
})

const filteredResults = computed(() =>
  classId.value ? results.value.filter((item) => item.classId === classId.value) : results.value
)
const pagedResults = computed(() => {
  const start = (resultPage.value - 1) * resultPageSize.value
  return filteredResults.value.slice(start, start + resultPageSize.value)
})

function roundLabel(row: RoundRecord): string {
  return `${row.roundName || row.roundCode}（${roundStatusMeta(row.status).label}）`
}

function resultMeta(status?: string): { label: string; tag: TagType } {
  switch (status) {
    case 'SELECTED':
      return { label: '中签', tag: 'success' }
    case 'WAITLIST':
      return { label: '候补', tag: 'warning' }
    case 'INVALID':
      return { label: '失效', tag: 'info' }
    case 'REJECTED':
      return { label: '未中签', tag: 'danger' }
    default:
      return { label: status || '未知', tag: 'info' }
  }
}

async function loadRounds(): Promise<void> {
  const page = await fetchRounds({
    pageNum: 1,
    pageSize: 100,
    termId: termId.value || undefined,
    mode: 'LOTTERY'
  })
  roundOptions.value = page.records
  if (roundOptions.value.length === 0) {
    roundId.value = ''
    Object.assign(stats, emptyStats())
    results.value = []
    return
  }
  if (!roundOptions.value.some((item) => item.id === roundId.value)) {
    const preferred =
      roundOptions.value.find((item) => item.status === 'RUNNING') ||
      roundOptions.value.find((item) => item.status === 'PUBLISHED') ||
      roundOptions.value[0]
    roundId.value = preferred.id
  }
  await loadAll()
}

async function loadAll(): Promise<void> {
  if (!roundId.value) return
  loading.value = true
  try {
    const [data] = await Promise.all([fetchRoundStatistics(roundId.value), loadResults()])
    Object.assign(stats, data)
  } finally {
    loading.value = false
  }
}

async function loadResults(): Promise<void> {
  if (!roundId.value) {
    results.value = []
    return
  }
  try {
    const page = await fetchLotteryResults({ roundId: roundId.value })
    results.value = page.records
    resultPage.value = 1
  } catch {
    results.value = []
  }
}

async function onTermChange(): Promise<void> {
  roundId.value = ''
  classId.value = ''
  results.value = []
  try {
    await loadRounds()
  } catch {
    // http.ts 已统一提示。
  }
}

async function handleRunLottery(): Promise<void> {
  const round = currentRound.value
  if (!round) return
  const executed = results.value.length > 0
  try {
    await ElMessageBox.confirm(
      executed
        ? `轮次「${round.roundName}」已有抽签结果，再次开奖将按幂等规则处理（已冻结结果不会被重复分配）。确认继续？`
        : `确认对轮次「${round.roundName}」执行抽签开奖？开奖后志愿将锁定并生成中签/候补结果。`,
      '执行开奖',
      { type: 'warning', confirmButtonText: '确认开奖', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  running.value = true
  try {
    const result = await runLottery(round.id)
    lastRun.value = result
    resultVisible.value = true
    ElMessage.success('开奖完成')
    await loadAll()
  } finally {
    running.value = false
  }
}

onMounted(async () => {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
  try {
    await loadRounds()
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
  margin-bottom: 16px;
}

.filter {
  width: 180px;
}

.round-filter {
  width: 260px;
}

.lottery-alert {
  margin-bottom: 14px;
}

.summary-grid {
  margin-bottom: 16px;
}

.cell-title {
  font-weight: 600;
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.dialog-hint {
  margin-top: 12px;
  font-size: 12px;
}
</style>