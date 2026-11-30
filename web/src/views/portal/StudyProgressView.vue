<template>
  <div class="page-container" v-loading="loading">
    <div class="page-heading">
      <div>
        <h2 class="page-title">学业进度</h2>
        <p class="page-subtitle">GPA、学期趋势与学业预警集中查看，帮助及时调整修读计划。</p>
      </div>
    </div>

    <template v-if="progress">
      <el-alert
        v-if="progress.warning?.hasWarning"
        type="warning"
        show-icon
        :closable="false"
        class="section-card"
        title="学业预警提示"
      >
        <template #default>
          <div>
            预警类型：{{ progress.warning.warnType || '—' }}
            <span v-if="progress.warning.level">（{{ progress.warning.level }}）</span>
            <span v-if="progress.warning.academicYear"> · 学年 {{ progress.warning.academicYear }}</span>
            <span v-if="progress.warning.gpa"> · GPA {{ progress.warning.gpa }}</span>
            <span v-if="progress.warning.failedCredits"> · 不及格学分 {{ progress.warning.failedCredits }}</span>
            <span v-if="progress.warning.ratio"> · 占比 {{ progress.warning.ratio }}</span>
          </div>
          <div class="muted">如对预警结果有疑问，请联系所在系部教学秘书核对。</div>
        </template>
      </el-alert>
      <el-alert
        v-else
        type="success"
        show-icon
        :closable="false"
        class="section-card"
        title="当前无学业预警"
        description="系统按学期 GPA 与不及格学分自动判定，结果以教务部正式通知为准。"
      />

      <div class="summary-grid">
        <div class="summary-item">
          <div class="label">当前学期 GPA</div>
          <div class="value primary">{{ displayGpa(progress.termGpa) }}</div>
          <div class="muted">{{ progress.termGpa ? `${progress.currentTermName} · ${progress.termCredits} 学分` : `${progress.currentTermName} · 暂无已发布成绩` }}</div>
        </div>
        <div class="summary-item">
          <div class="label">累计 GPA</div>
          <div class="value success">{{ progress.cumulativeGpa }}</div>
          <div class="muted">累计 {{ progress.cumulativeCredits }} 学分</div>
        </div>
        <div class="summary-item">
          <div class="label">累计学分绩点</div>
          <div class="value">{{ progress.cumulativeGradePoints }}</div>
          <div class="muted">Σ（课程绩点 × 学分）</div>
        </div>
        <div class="summary-item">
          <div class="label">学籍状态</div>
          <div class="value">{{ labelOf(STUDENT_STATUS_LABELS, progress.studyStatus) }}</div>
          <div class="muted">数据来自学籍档案</div>
        </div>
      </div>

      <el-card class="section-card" shadow="never">
        <template #header>
          <div class="card-header">
            <span>学期 GPA 趋势</span>
            <span class="muted">仅统计百分制/五级制课程，两级制不计入 GPA</span>
          </div>
        </template>
        <div ref="chartRef" class="chart"></div>
        <el-empty v-if="!progress.termHistory.length" description="暂无学期 GPA 快照" :image-size="60" />
      </el-card>

      <el-card class="section-card" shadow="never">
        <template #header>
          <span>学期 GPA 明细</span>
        </template>
        <el-table :data="progress.termHistory" border stripe size="small">
          <el-table-column prop="termName" label="学期" width="160" />
          <el-table-column prop="academicYear" label="学年" width="160" />
          <el-table-column prop="gpa" label="GPA" width="100" align="center" />
          <el-table-column prop="totalCredits" label="计入 GPA 学分" width="140" align="center" />
          <el-table-column prop="calcTime" label="计算时间" />
          <template #empty>
            <el-empty description="暂无数据" :image-size="60" />
          </template>
        </el-table>
      </el-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { fetchStudyProgress } from '@/api/portal'
import type { StudyProgress } from '@/api/types'
import { labelOf, STUDENT_STATUS_LABELS } from '@/utils/labels'

const loading = ref(false)
const progress = ref<StudyProgress | null>(null)
const chartRef = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null

/** 当前学期没有已发布成绩时后端返回 null，页面用“—”表示，避免出现空白。 */
function displayGpa(value: string | null | undefined) {
  return value === null || value === undefined || value === '' ? '—' : value
}

function renderChart() {
  if (!chartRef.value || !progress.value) return
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  const history = progress.value.termHistory
  chart.setOption({
    grid: { left: 48, right: 24, top: 36, bottom: 40 },
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(255, 255, 255, 0.96)',
      borderColor: 'rgba(24, 47, 92, 0.08)',
      textStyle: { color: '#24324d' },
      extraCssText: 'box-shadow: 0 12px 30px rgba(20, 33, 61, 0.12); border-radius: 10px;'
    },
    xAxis: {
      type: 'category',
      data: history.map((item) => item.termName),
      axisLine: { lineStyle: { color: '#dbe4f5' } },
      axisTick: { show: false },
      axisLabel: { color: '#6b7a99' }
    },
    yAxis: {
      type: 'value',
      min: 0,
      max: 5,
      name: 'GPA',
      nameTextStyle: { color: '#8a99b5' },
      axisLabel: { color: '#8a99b5' },
      splitLine: { lineStyle: { color: '#eef2f8' } }
    },
    series: [
      {
        name: '学期 GPA',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 8,
        data: history.map((item) => Number(item.gpa)),
        lineStyle: { width: 3, color: '#2f6bff' },
        itemStyle: {
          color: '#ffffff',
          borderColor: '#2f6bff',
          borderWidth: 2
        },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(47, 107, 255, 0.24)' },
            { offset: 1, color: 'rgba(47, 107, 255, 0.01)' }
          ])
        }
      }
    ]
  })
}

function handleResize() {
  chart?.resize()
}

async function loadData() {
  loading.value = true
  try {
    progress.value = await fetchStudyProgress()
    await nextTick()
    renderChart()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
.chart {
  width: 100%;
  height: 320px;
}
</style>