<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的评教结果</h2>
        <p class="page-subtitle">查看本人各教学班的评教汇总结果。结果均为聚合数据，不包含任何学生身份信息。</p>
      </div>
      <el-button :icon="Refresh" @click="loadData">刷新</el-button>
    </div>

    <el-alert
      class="result-tip"
      type="info"
      show-icon
      :closable="false"
      title="评教结果仅展示教学班层面的汇总数据"
      description="匿名评教机制下，教师可查看参评人数、参评率与平均分，无法查看单份学生评价或学生身份。"
    />

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">参评教学班</div>
        <div class="value">{{ filteredItems.length }}</div>
      </div>
      <div class="summary-item">
        <div class="label">已参评人次</div>
        <div class="value">{{ totalRecords }}</div>
      </div>
      <div class="summary-item">
        <div class="label">应参评学生</div>
        <div class="value">{{ totalStudents }}</div>
      </div>
      <div class="summary-item">
        <div class="label">综合平均分</div>
        <div class="value primary">{{ formatScore(overallAvgScore) }}</div>
      </div>
      <div class="summary-item">
        <div class="label">整体参评率</div>
        <div class="value">{{ totalStudents ? formatPercent(totalRecords, totalStudents) : '—' }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="taskFilter" placeholder="全部评教任务" class="task-filter" clearable>
          <el-option v-for="option in taskOptions" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <span class="muted">共 {{ filteredItems.length }} 条评教汇总记录</span>
      </div>
    </el-card>

    <el-card class="panel" shadow="never">
      <el-table v-loading="loading" :data="filteredItems" stripe class="data-table" empty-text="暂无评教结果">
        <el-table-column label="评教任务" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ taskTitle(row.taskId) }}</template>
        </el-table-column>
        <el-table-column label="教学班" prop="classCode" width="130" />
        <el-table-column label="课程" prop="courseName" min-width="180" show-overflow-tooltip />
        <el-table-column label="应参评" prop="studentCount" width="90" align="right" />
        <el-table-column label="已参评" prop="recordCount" width="90" align="right" />
        <el-table-column label="参评率" width="100" align="right">
          <template #default="{ row }">
            {{ formatPercent(Number(row.recordCount), Number(row.studentCount)) }}
          </template>
        </el-table-column>
        <el-table-column label="平均分" width="100" align="right">
          <template #default="{ row }">
            <span class="score-text">{{ formatScore(row.avgScore) }}</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card v-if="filteredItems.length" class="panel" shadow="never">
      <div class="panel-header">
        <div class="panel-title">各教学班平均分</div>
        <span class="muted">平均分按评教任务与教学班聚合</span>
      </div>
      <StatBars :items="scoreBars" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import StatBars from '@/components/grade/StatBars.vue'
import {
  fetchEvalResults,
  fetchEvalTasks,
  type EvalResultItem,
  type EvalTaskRow
} from '@/api/grades'
import { formatPercent, formatScore } from '@/utils/gradeLabels'

const items = ref<EvalResultItem[]>([])
const taskList = ref<EvalTaskRow[]>([])
const loading = ref(false)
const taskFilter = ref('')

const totalRecords = computed(() =>
  filteredItems.value.reduce((sum, item) => sum + (Number(item.recordCount) || 0), 0)
)

const totalStudents = computed(() =>
  filteredItems.value.reduce((sum, item) => sum + (Number(item.studentCount) || 0), 0)
)

const overallAvgScore = computed(() => {
  let weighted = 0
  let count = 0
  for (const item of filteredItems.value) {
    const records = Number(item.recordCount) || 0
    const avg = Number(item.avgScore)
    if (records > 0 && !Number.isNaN(avg)) {
      weighted += avg * records
      count += records
    }
  }
  return count > 0 ? (weighted / count).toFixed(2) : null
})

const filteredItems = computed(() => {
  if (!taskFilter.value) return items.value
  return items.value.filter((item) => String(item.taskId) === taskFilter.value)
})

const taskOptions = computed(() => {
  const seen = new Set<string>()
  const options: { value: string; label: string }[] = []
  for (const item of items.value) {
    const id = String(item.taskId)
    if (!seen.has(id)) {
      seen.add(id)
      options.push({ value: id, label: taskTitle(item.taskId) })
    }
  }
  return options
})

const scoreBars = computed(() =>
  filteredItems.value.map((item) => ({
    label: `${item.classCode || item.courseName}`,
    value: Number(item.avgScore) || 0
  }))
)

function taskTitle(taskId: string): string {
  const id = String(taskId)
  const task = taskList.value.find((item) => String(item.id) === id)
  return task?.title || '评教任务'
}

async function loadData(): Promise<void> {
  loading.value = true
  try {
    const [results, tasksPage] = await Promise.all([
      fetchEvalResults(),
      fetchEvalTasks({ pageNum: 1, pageSize: 200 })
    ])
    items.value = results.items
    taskList.value = tasksPage.records
  } catch {
    items.value = []
    taskList.value = []
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.result-tip {
  margin-bottom: 16px;
  border-radius: 12px;
}

.filters {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.task-filter {
  width: 280px;
}

.panel-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.panel-title {
  color: var(--jwc-ink);
  font-size: 15px;
  font-weight: 600;
}

.score-text {
  color: var(--jwc-ink);
  font-weight: 600;
}
</style>