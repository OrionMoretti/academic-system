<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">考试统计分析</h2>
        <p class="page-subtitle">按学期查看考试总量、发布进度与考试类型分布，辅助安排考务工作。</p>
      </div>
      <div class="heading-actions">
        <el-select v-model="termId" placeholder="全部学期" class="term-select" clearable @change="loadAll">
          <el-option v-for="option in termOptions" :key="option.id" :label="option.name" :value="option.id" />
        </el-select>
        <el-button :icon="Refresh" :loading="loading" @click="loadAll">刷新</el-button>
      </div>
    </div>

    <div v-loading="loading">
      <div class="summary-grid">
        <div class="summary-item">
          <div class="label">考试总数</div>
          <div class="value primary">{{ statistics.total }}</div>
        </div>
        <div class="summary-item">
          <div class="label">已发布</div>
          <div class="value success">{{ statistics.published }}</div>
        </div>
        <div class="summary-item">
          <div class="label">草稿</div>
          <div class="value">{{ statistics.draft }}</div>
        </div>
        <div class="summary-item">
          <div class="label">考场总数</div>
          <div class="value">{{ statistics.roomCount }}</div>
        </div>
      </div>

      <el-empty
        v-if="!loading && totalCount === 0"
        description="当前学期暂无考试数据"
        :image-size="90"
      />
      <div v-else class="chart-grid">
        <el-card class="panel" shadow="never">
          <template #header>
            <div class="panel-header">
              <span>按考试状态分布</span>
              <span class="muted">共 {{ totalCount }} 场考试</span>
            </div>
          </template>
          <div class="bar-list">
            <div v-for="item in statusDistribution" :key="item.label" class="bar-row">
              <span class="bar-label">{{ item.label }}</span>
              <div class="bar-track">
                <div class="bar-fill" :style="{ width: `${barPercent(item.count)}%`, background: item.color }" />
              </div>
              <span class="bar-value">{{ item.count }} 场 · {{ barPercent(item.count) }}%</span>
            </div>
          </div>
        </el-card>

        <el-card class="panel" shadow="never">
          <template #header>
            <div class="panel-header">
              <span>按考试类型分布</span>
              <span class="muted">按安排表中的考试类型统计</span>
            </div>
          </template>
          <div v-if="typeLoading" class="type-loading">正在统计各类型考试数量…</div>
          <div v-else class="bar-list">
            <div v-for="item in typeDistribution" :key="item.label" class="bar-row">
              <span class="bar-label">{{ item.label }}</span>
              <div class="bar-track">
                <div class="bar-fill" :style="{ width: `${barPercent(item.count)}%`, background: item.color }" />
              </div>
              <span class="bar-value">{{ item.count }} 场 · {{ barPercent(item.count) }}%</span>
            </div>
          </div>
        </el-card>
      </div>
    </div>

    <el-card class="panel note-panel" shadow="never">
      <template #header>
        <div class="panel-header"><span>统计说明</span></div>
      </template>
      <ul class="note-list">
        <li>「考试总数」「已发布」「草稿」「考场总数」来源于考试统计接口，按所选学期实时汇总。</li>
        <li>「按考试类型分布」分别统计期末考试、补考、缓考、统考的考试安排数量，与状态分布相互独立。</li>
        <li>已发布考试如需调整安排，需先取消后重新创建草稿；发布前请确认考场、监考与冲突检测结果。</li>
      </ul>
    </el-card>
  </div>
</template>

<script setup lang="ts">
/**
 * 管理端 - 考试统计分析。
 * 通过统计接口获取总览数据，并分类型统计考试数量，以进度条形式展示状态与类型分布。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { fetchCurrentTerm, fetchOptions, type BaseOption } from '@/api/base'
import { fetchExams, fetchExamStatistics, type ExamStatistics, type ExamType } from '@/api/exams'

/** 考试类型分布配置（颜色仅用于进度条展示） */
const EXAM_TYPE_BARS: Array<{ type: ExamType; label: string; color: string }> = [
  { type: 'FINAL', label: '期末考试', color: '#2f6bff' },
  { type: 'MAKEUP', label: '补考', color: '#f59e0b' },
  { type: 'DELAYED', label: '缓考', color: '#14b8d4' },
  { type: 'UNIFIED', label: '统考', color: '#8b5cf6' }
]

const loading = ref(false)
const typeLoading = ref(false)
const termOptions = ref<BaseOption[]>([])
const termId = ref('')
const statistics = reactive<ExamStatistics>({ termId: '', total: '0', published: '0', draft: '0', roomCount: '0' })
const typeCounts = reactive<Record<string, number>>({ FINAL: 0, MAKEUP: 0, DELAYED: 0, UNIFIED: 0 })

/** 考试总数（统计接口返回字符串，这里转成数字用于计算） */
const totalCount = computed(() => Number(statistics.total) || 0)

/** 状态分布：已发布、草稿、其它（已结束或已取消） */
const statusDistribution = computed(() => {
  const total = totalCount.value
  const published = Number(statistics.published) || 0
  const draft = Number(statistics.draft) || 0
  const other = Math.max(total - published - draft, 0)
  return [
    { label: '已发布', count: published, color: '#2f6bff' },
    { label: '草稿', count: draft, color: '#94a3b8' },
    { label: '其它（已结束 / 已取消）', count: other, color: '#c4b5fd' }
  ]
})

/** 类型分布 */
const typeDistribution = computed(() => {
  return EXAM_TYPE_BARS.map((item) => ({
    label: item.label,
    count: Number(typeCounts[item.type]) || 0,
    color: item.color
  }))
})

/** 计算百分比（总数 0 时返回 0） */
function barPercent(count: number): number {
  const total = totalCount.value
  if (!total) return 0
  return Math.min(100, Math.round((count / total) * 100))
}

/** 加载学期下拉 */
async function loadTermOptions(): Promise<void> {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
}

/** 加载统计总览 */
async function loadStatistics(): Promise<void> {
  const data = await fetchExamStatistics(termId.value || undefined)
  statistics.termId = data.termId ?? ''
  statistics.total = data.total ?? '0'
  statistics.published = data.published ?? '0'
  statistics.draft = data.draft ?? '0'
  statistics.roomCount = data.roomCount ?? '0'
}

/** 分类型统计：逐个类型请求分页接口，只取分页 total */
async function loadTypeStatistics(): Promise<void> {
  typeLoading.value = true
  try {
    const results = await Promise.all(
      EXAM_TYPE_BARS.map(async (item) => {
        const result = await fetchExams({
          termId: termId.value || undefined,
          examType: item.type,
          pageNum: 1,
          pageSize: 1
        })
        return { type: item.type, total: Number(result.total) || 0 }
      })
    )
    results.forEach((item) => {
      typeCounts[item.type] = item.total
    })
  } catch {
    EXAM_TYPE_BARS.forEach((item) => {
      typeCounts[item.type] = 0
    })
  } finally {
    typeLoading.value = false
  }
}

/** 加载全部数据 */
async function loadAll(): Promise<void> {
  loading.value = true
  try {
    await Promise.all([loadStatistics(), loadTypeStatistics()])
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await loadTermOptions()
  try {
    const current = await fetchCurrentTerm()
    if (current?.id) termId.value = current.id
  } catch {
    // 获取当前学期失败时默认查询全部学期
  }
  await loadAll()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.term-select {
  width: 220px;
}

.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  color: var(--jwc-ink);
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.bar-list {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.bar-row {
  display: grid;
  grid-template-columns: 170px minmax(0, 1fr) 130px;
  align-items: center;
  gap: 12px;
}

.bar-label {
  color: var(--jwc-text);
  font-size: 14px;
}

.bar-track {
  height: 12px;
  border-radius: 999px;
  background: rgba(24, 47, 92, 0.08);
  overflow: hidden;
}

.bar-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.3s ease;
}

.bar-value {
  text-align: right;
  color: var(--jwc-muted);
  font-size: 13px;
}

.type-loading {
  padding: 24px 0;
  text-align: center;
  color: var(--jwc-muted);
}

.note-panel {
  margin-top: 8px;
}

.note-list {
  margin: 0;
  padding-left: 20px;
  color: var(--jwc-muted);
  font-size: 13px;
  line-height: 2;
}

@media (max-width: 900px) {
  .chart-grid {
    grid-template-columns: 1fr;
  }

  .bar-row {
    grid-template-columns: 120px minmax(0, 1fr) 110px;
  }
}
</style>