<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">数据看板</h2>
        <p class="page-subtitle">选课、成绩、绩点、重修与学业预警的实时概览。</p>
      </div>
      <el-button :loading="loading" @click="loadAll">刷新数据</el-button>
    </div>

    <div class="stat-grid" v-loading="loading">
      <div class="stat-card">
        <div class="stat-label">在校学生</div>
        <div class="stat-value">{{ stats.totalStudents }}</div>
        <div class="stat-hint">学籍状态为在籍</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">任课教师</div>
        <div class="stat-value">{{ stats.totalTeachers }}</div>
        <div class="stat-hint">在职教师</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">课程数</div>
        <div class="stat-value">{{ stats.totalCourses }}</div>
        <div class="stat-hint">课程库启用课程</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">本学期教学班</div>
        <div class="stat-value">{{ stats.totalClasses }}</div>
        <div class="stat-hint">状态为开放</div>
      </div>
      <div class="stat-card warn">
        <div class="stat-label">待审批任务</div>
        <div class="stat-value">{{ stats.pendingApplications }}</div>
        <div class="stat-hint">流程待办</div>
      </div>
      <div class="stat-card warn">
        <div class="stat-label">活跃预警</div>
        <div class="stat-value">{{ stats.activeWarnings }}</div>
        <div class="stat-hint">待跟进预警记录</div>
      </div>
    </div>

    <el-row :gutter="16" class="chart-row">
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>成绩区间分布</span>
              <span class="chart-sub">已发布且有效成绩</span>
            </div>
          </template>
          <BaseChart :option="gradeOption" height="300px" />
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>选课热度 TOP 8</span>
              <span class="chart-sub">按已选人数排序</span>
            </div>
          </template>
          <BaseChart :option="heatOption" height="300px" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="chart-row">
      <el-col :xs="24" :lg="8">
        <el-card shadow="never" class="chart-card">
          <template #header><span>整体及格率</span></template>
          <div class="pass-wrap">
            <el-progress
              type="dashboard"
              :percentage="Number(pass.rate)"
              :width="150"
              :stroke-width="12"
              color="#2f6bff"
            />
            <div class="pass-meta">
              <div>成绩记录 <b>{{ pass.total }}</b> 条</div>
              <div>及格 <b>{{ pass.passed }}</b> 条</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="16">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="chart-header">
              <span>预警构成</span>
              <span class="chart-sub">按预警类型</span>
            </div>
          </template>
          <BaseChart :option="warningOption" height="240px" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import {
  dashboardApi,
  type DashboardBucket,
  type DashboardHeat,
  type DashboardPassRate,
  type DashboardStat,
  type DashboardWarningSummary
} from '@/api/dashboard'

const loading = ref(false)
const stats = ref<DashboardStat>({
  totalStudents: 0,
  totalTeachers: 0,
  totalCourses: 0,
  totalClasses: 0,
  pendingApplications: 0,
  activeWarnings: 0
})
const grade = ref<DashboardBucket[]>([])
const heat = ref<DashboardHeat[]>([])
const pass = ref<DashboardPassRate>({ total: 0, passed: 0, rate: 0 })
const warnings = ref<DashboardWarningSummary>({ total: 0, byLevel: [], byType: [], recent: [] })

const gradeOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'item' },
  legend: { bottom: 0, icon: 'circle' },
  series: [
    {
      type: 'pie',
      radius: ['46%', '70%'],
      center: ['50%', '45%'],
      itemStyle: { borderRadius: 8, borderColor: '#fff', borderWidth: 3 },
      label: { formatter: '{b}\n{d}%' },
      data: grade.value.map((item) => ({ name: item.label, value: Number(item.count) }))
    }
  ]
}))

const heatOption = computed<EChartsOption>(() => ({
  grid: { left: 10, right: 30, top: 10, bottom: 0, containLabel: true },
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  xAxis: { type: 'value', name: '已选人数', splitLine: { lineStyle: { color: '#eef2fb' } } },
  yAxis: {
    type: 'category',
    inverse: true,
    data: heat.value.map((item) => item.courseName || item.className || item.classCode),
    axisLabel: { width: 110, overflow: 'truncate' }
  },
  series: [
    {
      type: 'bar',
      barWidth: 14,
      itemStyle: { borderRadius: [0, 8, 8, 0], color: '#2f6bff' },
      data: heat.value.map((item) => Number(item.selectedCount))
    }
  ]
}))

const warningOption = computed<EChartsOption>(() => ({
  grid: { left: 10, right: 20, top: 20, bottom: 0, containLabel: true },
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  xAxis: { type: 'category', data: warnings.value.byType.map((item) => item.label) },
  yAxis: { type: 'value', splitLine: { lineStyle: { color: '#eef2fb' } } },
  series: [
    {
      type: 'bar',
      barWidth: 36,
      itemStyle: { borderRadius: [8, 8, 0, 0], color: '#f59e0b' },
      data: warnings.value.byType.map((item) => Number(item.count))
    }
  ]
}))

async function loadAll() {
  loading.value = true
  try {
    const [s, g, h, p, w] = await Promise.all([
      dashboardApi.stats(),
      dashboardApi.gradeDistribution(),
      dashboardApi.selectionHeat(8),
      dashboardApi.passRate(),
      dashboardApi.warnings()
    ])
    stats.value = s
    grade.value = g
    heat.value = h
    pass.value = p
    warnings.value = w
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.stat-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 14px;
}
.stat-card {
  padding: 18px 20px;
  border-radius: var(--jwc-radius);
  background: #fff;
  box-shadow: 0 8px 24px rgba(23, 43, 99, 0.06);
}
.stat-card.warn {
  background: linear-gradient(135deg, #fff8ed, #fff);
}
.stat-label {
  color: var(--jwc-muted);
  font-size: 13px;
}
.stat-value {
  margin-top: 10px;
  font-size: 28px;
  font-weight: 700;
  color: var(--jwc-ink);
}
.stat-hint {
  margin-top: 4px;
  color: #9aa8c2;
  font-size: 12px;
}
.chart-row {
  margin-top: 16px;
}
.chart-card {
  border-radius: var(--jwc-radius);
}
.chart-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}
.chart-sub {
  color: var(--jwc-muted);
  font-size: 12px;
}
.pass-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 24px;
  min-height: 210px;
}
.pass-meta {
  color: var(--jwc-muted);
  line-height: 2;
}
.pass-meta b {
  color: var(--jwc-ink);
}
@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>