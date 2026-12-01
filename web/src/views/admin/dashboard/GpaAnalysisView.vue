<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">GPA 分布</h2>
        <p class="page-subtitle">按累计 GPA 区间统计学生人数，识别绩点风险群体。</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-card shadow="never" class="chart-card">
      <template #header>
        <div class="chart-header">
          <span>累计 GPA 分布</span>
          <span class="chart-sub">不含两级制课程</span>
        </div>
      </template>
      <BaseChart :option="option" height="380px" />
    </el-card>

    <el-card shadow="never" class="hint-card">
      <div class="hint-title">怎么看这张图</div>
      <p>GPA 低于 2.0 的学生可能触发学业预警；2.0～2.5 为需要重点关注区间。点击左侧“学业预警”可查看具体名单。</p>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import { dashboardApi, type DashboardBucket } from '@/api/dashboard'

const loading = ref(false)
const buckets = ref<DashboardBucket[]>([])

const option = computed<EChartsOption>(() => ({
  grid: { left: 20, right: 20, top: 30, bottom: 30, containLabel: true },
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  xAxis: { type: 'category', data: buckets.value.map((item) => item.label) },
  yAxis: { type: 'value', name: '人数', splitLine: { lineStyle: { color: '#eef2fb' } } },
  series: [
    {
      type: 'bar',
      barWidth: 48,
      label: { show: true, position: 'top', formatter: '{c} 人' },
      itemStyle: {
        borderRadius: [10, 10, 0, 0],
        color: (params: { dataIndex: number }) =>
          ['#ef4444', '#f59e0b', '#2f6bff', '#22c55e', '#14b8a6', '#8b5cf6'][params.dataIndex]
      },
      data: buckets.value.map((item) => Number(item.count))
    }
  ]
}))

async function load() {
  loading.value = true
  try {
    buckets.value = await dashboardApi.gpaDistribution()
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.chart-card,
.hint-card {
  border-radius: var(--jwc-radius);
}
.hint-card {
  margin-top: 16px;
}
.chart-header {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
}
.chart-sub {
  color: var(--jwc-muted);
  font-size: 12px;
}
.hint-title {
  font-weight: 600;
  color: var(--jwc-ink);
  margin-bottom: 6px;
}
.hint-card p {
  margin: 0;
  color: var(--jwc-muted);
  line-height: 1.8;
}
</style>