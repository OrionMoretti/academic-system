<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">成绩分析</h2>
        <p class="page-subtitle">按成绩区间统计分布，观察课程整体及格情况。</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">成绩记录</div>
        <div class="stat-value">{{ pass.total }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">及格记录</div>
        <div class="stat-value">{{ pass.passed }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">及格率</div>
        <div class="stat-value">{{ pass.rate }}%</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">不及格记录</div>
        <div class="stat-value">{{ failCount }}</div>
      </div>
    </div>

    <el-card shadow="never" class="chart-card">
      <template #header><span>成绩区间分布</span></template>
      <BaseChart :option="option" height="360px" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import { dashboardApi, type DashboardBucket, type DashboardPassRate } from '@/api/dashboard'

const loading = ref(false)
const buckets = ref<DashboardBucket[]>([])
const pass = ref<DashboardPassRate>({ total: 0, passed: 0, rate: 0 })
const failCount = computed(() => Number(pass.value.total) - Number(pass.value.passed))

const option = computed<EChartsOption>(() => ({
  grid: { left: 20, right: 20, top: 40, bottom: 30, containLabel: true },
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  xAxis: { type: 'category', data: buckets.value.map((item) => item.label) },
  yAxis: { type: 'value', name: '人次', splitLine: { lineStyle: { color: '#eef2fb' } } },
  series: [
    {
      type: 'bar',
      barWidth: 44,
      label: { show: true, position: 'top' },
      itemStyle: {
        borderRadius: [10, 10, 0, 0],
        color: (params: { dataIndex: number }) =>
          ['#ef4444', '#f59e0b', '#2f6bff', '#22c55e', '#14b8a6'][params.dataIndex]
      },
      data: buckets.value.map((item) => Number(item.count))
    }
  ]
}))

async function load() {
  loading.value = true
  try {
    const [b, p] = await Promise.all([dashboardApi.gradeDistribution(), dashboardApi.passRate()])
    buckets.value = b
    pass.value = p
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}
.stat-card {
  padding: 18px 20px;
  border-radius: var(--jwc-radius);
  background: #fff;
  box-shadow: 0 8px 24px rgba(23, 43, 99, 0.06);
}
.stat-label {
  color: var(--jwc-muted);
  font-size: 13px;
}
.stat-value {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 700;
  color: var(--jwc-ink);
}
.chart-card {
  border-radius: var(--jwc-radius);
}
@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>