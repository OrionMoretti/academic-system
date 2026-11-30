<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的统考成绩</h2>
        <p class="page-subtitle">查看本人计算机等级、英语等级等统考成绩、等级结果与证书编号。</p>
      </div>
      <div class="heading-actions">
        <el-button :icon="Refresh" :loading="loading" @click="loadRows">刷新</el-button>
      </div>
    </div>

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">成绩记录</div>
        <div class="value primary">{{ rows.length }}</div>
      </div>
      <div class="summary-item">
        <div class="label">有效成绩</div>
        <div class="value success">{{ validCount }}</div>
      </div>
      <div class="summary-item">
        <div class="label">已获证书</div>
        <div class="value">{{ certificateCount }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="query.examType" placeholder="全部考试类型" class="filter" clearable>
          <el-option v-for="option in UNIFIED_EXAM_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <el-input v-model="query.keyword" placeholder="考试名称 / 证书编号" class="filter filter-wide" clearable />
        <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
      </div>

      <el-empty v-if="!loading && filteredRows.length === 0" description="暂无统考成绩" :image-size="90" />
      <el-table v-else v-loading="loading" :data="filteredRows" stripe class="data-table" empty-text="暂无统考成绩">
        <el-table-column label="考试类型" width="130">
          <template #default="{ row }">
            <el-tag :type="unifiedExamTypeTagType(row.examType)" effect="plain" size="small">
              {{ UNIFIED_EXAM_TYPE_LABELS[row.examType as UnifiedExamType] || row.examType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="examName" label="考试名称" min-width="220" show-overflow-tooltip />
        <el-table-column prop="examDate" label="考试日期" width="120" />
        <el-table-column label="分数" width="90">
          <template #default="{ row }">
            <span class="score-text">{{ row.score || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="等级结果" width="120">
          <template #default="{ row }">{{ row.levelResult || '-' }}</template>
        </el-table-column>
        <el-table-column label="证书编号" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.certificateNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'VALID' ? 'success' : 'danger'" effect="light" size="small">
              {{ UNIFIED_SCORE_STATUS_LABELS[row.status as UnifiedScoreStatus] || row.status }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
/**
 * 学生端 - 我的统考成绩。
 * 调用 /api/exams/unified-scores/my 获取当前学生的统考成绩，支持按类型与关键字本地筛选。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { Refresh, RefreshLeft } from '@element-plus/icons-vue'
import {
  fetchMyUnifiedScores,
  UNIFIED_EXAM_TYPE_LABELS,
  UNIFIED_SCORE_STATUS_LABELS,
  type MyUnifiedScoreRow,
  type UnifiedExamType,
  type UnifiedScoreStatus
} from '@/api/exams'

/** 统考类型筛选项 */
const UNIFIED_EXAM_TYPE_OPTIONS: Array<{ value: UnifiedExamType; label: string }> = [
  { value: 'COMPUTER_LEVEL', label: UNIFIED_EXAM_TYPE_LABELS.COMPUTER_LEVEL },
  { value: 'ENGLISH_LEVEL', label: UNIFIED_EXAM_TYPE_LABELS.ENGLISH_LEVEL },
  { value: 'OTHER', label: UNIFIED_EXAM_TYPE_LABELS.OTHER }
]

const loading = ref(false)
const rows = ref<MyUnifiedScoreRow[]>([])
const query = reactive({ examType: '', keyword: '' })

/** 本地筛选后的成绩列表 */
const filteredRows = computed(() => {
  const keyword = query.keyword.trim().toLowerCase()
  return rows.value.filter((row) => {
    if (query.examType && row.examType !== query.examType) return false
    if (!keyword) return true
    return [row.examName, row.certificateNo, row.levelResult]
      .filter((value): value is string => Boolean(value))
      .some((value) => value.toLowerCase().includes(keyword))
  })
})

const validCount = computed(() => rows.value.filter((row) => row.status === 'VALID').length)
const certificateCount = computed(() => rows.value.filter((row) => Boolean(row.certificateNo)).length)

/** 重置筛选 */
function handleReset(): void {
  query.examType = ''
  query.keyword = ''
}

/** 统考类型标签颜色 */
function unifiedExamTypeTagType(value: string): '' | 'success' | 'warning' | 'info' {
  if (value === 'COMPUTER_LEVEL') return 'success'
  if (value === 'ENGLISH_LEVEL') return 'warning'
  return 'info'
}

/** 加载我的统考成绩 */
async function loadRows(): Promise<void> {
  loading.value = true
  try {
    rows.value = await fetchMyUnifiedScores()
  } catch {
    rows.value = []
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await loadRows()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.filter {
  width: 170px;
}

.filter-wide {
  width: 260px;
}

.data-table {
  width: 100%;
}

.score-text {
  font-weight: 700;
  color: var(--jwc-brand);
}

@media (max-width: 900px) {
  .filter,
  .filter-wide {
    width: 100%;
  }
}
</style>