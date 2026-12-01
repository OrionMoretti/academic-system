<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">重修趋势</h2>
        <p class="page-subtitle">按学期统计重修与刷分重修人次，观察课程通过情况变化。</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-card shadow="never" class="chart-card">
      <template #header><span>各学期重修人次</span></template>
      <BaseChart :option="option" height="380px" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import { dashboardApi, type DashboardTrend } from '@/api/dashboard'

const loading = ref(false)
const rows = ref<DashboardTrend[]>([])

const option = computed<EChartsOption>(() => ({
  grid: { left: 20, right: 30, top: 40, bottom: 30, containLabel: true },
  tooltip: { trigger: 'axis' },
  xAxis: { type: 'category', boundaryGap: false, data: rows.value.map((item) => item.termName) },
  yAxis: { type: 'value', name: '人次', splitLine: { lineStyle: { color: '#eef2fb' } } },
  series: [
    {
      type: 'line',
      smooth: true,
      symbolSize: 8,
      lineStyle: { width: 3, color: '#2f6bff' },
      itemStyle: { color: '#2f6bff' },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 0,
          y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(47, 107, 255, 0.26)' },
            { offset: 1, color: 'rgba(47, 107, 255, 0.02)' }
          ]
        }
      },
      data: rows.value.map((item) => Number(item.count))
    }
  ]
}))

async function load() {
  loading.value = true
  try {
    rows.value = await dashboardApi.retakeTrend()
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.chart-card {
  border-radius: var(--jwc-radius);
}
</style>