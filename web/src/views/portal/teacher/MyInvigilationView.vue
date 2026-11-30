<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的监考</h2>
        <p class="page-subtitle">查看本人参与监考的考试安排、考场位置与监考角色，请提前到达考场。</p>
      </div>
      <div class="heading-actions">
        <el-button :icon="Refresh" :loading="loading" @click="loadRows">刷新</el-button>
      </div>
    </div>

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">监考总场次</div>
        <div class="value primary">{{ rows.length }}</div>
      </div>
      <div class="summary-item">
        <div class="label">主监考</div>
        <div class="value">{{ chiefCount }}</div>
      </div>
      <div class="summary-item">
        <div class="label">普通监考</div>
        <div class="value">{{ normalCount }}</div>
      </div>
      <div class="summary-item">
        <div class="label">已完成场次</div>
        <div class="value success">{{ finishedCount }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="query.examType" placeholder="全部考试类型" class="filter" clearable>
          <el-option v-for="option in EXAM_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="考试名称 / 课程 / 考场"
          class="filter filter-wide"
          clearable
        />
        <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
      </div>

      <el-empty
        v-if="!loading && filteredRows.length === 0"
        description="暂无监考安排"
        :image-size="90"
      />
      <el-table
        v-else
        v-loading="loading"
        :data="filteredRows"
        stripe
        class="data-table"
        empty-text="暂无监考安排"
      >
        <el-table-column prop="examNo" label="考试编号" width="150" show-overflow-tooltip />
        <el-table-column label="考试名称" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <div>{{ row.examName }}</div>
            <div class="muted">{{ row.courseName || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="考试类型" width="110">
          <template #default="{ row }">
            <el-tag :type="examTypeTagType(row.examType)" effect="plain" size="small">
              {{ EXAM_TYPE_LABELS[row.examType as ExamType] || row.examType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="examDate" label="考试日期" width="120" />
        <el-table-column label="考试时间" width="130">
          <template #default="{ row }">{{ row.startTime }} - {{ row.endTime }}</template>
        </el-table-column>
        <el-table-column label="考场" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.buildingName || '' }}{{ row.roomNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="监考角色" width="110">
          <template #default="{ row }">
            <el-tag :type="row.role === 'CHIEF' ? 'danger' : 'primary'" effect="light" size="small">
              {{ INVIGILATOR_ROLE_LABELS[row.role as InvigilatorRole] || row.role }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="考试状态" width="100">
          <template #default="{ row }">
            <el-tag :type="examStatusTagType(row.status)" effect="light" size="small">
              {{ EXAM_STATUS_LABELS[row.status as ExamStatus] || row.status }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
/**
 * 教师端 - 我的监考。
 * 调用 /api/exams/my-invigilation 获取当前教师全部监考安排，支持按类型和关键字本地筛选。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { Refresh, RefreshLeft } from '@element-plus/icons-vue'
import {
  fetchMyInvigilation,
  EXAM_STATUS_LABELS,
  EXAM_TYPE_LABELS,
  INVIGILATOR_ROLE_LABELS,
  type ExamStatus,
  type ExamType,
  type InvigilatorRole,
  type MyInvigilationRow
} from '@/api/exams'

/** 考试类型筛选项 */
const EXAM_TYPE_OPTIONS: Array<{ value: ExamType; label: string }> = [
  { value: 'FINAL', label: EXAM_TYPE_LABELS.FINAL },
  { value: 'MAKEUP', label: EXAM_TYPE_LABELS.MAKEUP },
  { value: 'DELAYED', label: EXAM_TYPE_LABELS.DELAYED },
  { value: 'UNIFIED', label: EXAM_TYPE_LABELS.UNIFIED }
]

const loading = ref(false)
const rows = ref<MyInvigilationRow[]>([])
const query = reactive({ examType: '', keyword: '' })

/** 按考试日期与开始时间升序展示 */
const sortedRows = computed(() => {
  return [...rows.value].sort((left, right) => {
    const leftKey = `${left.examDate || ''} ${left.startTime || ''}`
    const rightKey = `${right.examDate || ''} ${right.startTime || ''}`
    return leftKey.localeCompare(rightKey)
  })
})

/** 本地筛选后的监考列表 */
const filteredRows = computed(() => {
  const keyword = query.keyword.trim().toLowerCase()
  return sortedRows.value.filter((row) => {
    if (query.examType && row.examType !== query.examType) return false
    if (!keyword) return true
    return [row.examName, row.courseName, row.examNo, row.roomNo, row.buildingName]
      .filter((value): value is string => Boolean(value))
      .some((value) => value.toLowerCase().includes(keyword))
  })
})

const chiefCount = computed(() => rows.value.filter((row) => row.role === 'CHIEF').length)
const normalCount = computed(() => rows.value.filter((row) => row.role === 'INVIGILATOR').length)
const finishedCount = computed(() => rows.value.filter((row) => row.status === 'FINISHED').length)

/** 考试类型标签颜色 */
function examTypeTagType(value: string): '' | 'success' | 'warning' | 'info' {
  if (value === 'FINAL') return ''
  if (value === 'MAKEUP') return 'warning'
  if (value === 'DELAYED') return 'success'
  return 'info'
}

/** 考试状态标签颜色 */
function examStatusTagType(value: string): '' | 'success' | 'warning' | 'info' | 'danger' {
  if (value === 'PUBLISHED') return 'success'
  if (value === 'DRAFT') return 'info'
  if (value === 'CANCELED') return 'danger'
  return 'warning'
}

/** 重置本地筛选 */
function handleReset(): void {
  query.examType = ''
  query.keyword = ''
}

/** 加载我的监考列表 */
async function loadRows(): Promise<void> {
  loading.value = true
  try {
    rows.value = await fetchMyInvigilation()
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

@media (max-width: 900px) {
  .filter,
  .filter-wide {
    width: 100%;
  }
}
</style>