<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">累计学分结构</h2>
        <p class="page-subtitle">按课程类别统计全体学生累计已获学分，用于观察各模块学分产出规模。</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-card shadow="never" class="chart-card">
      <template #header><span>各类别累计已修学分（全体学生）</span></template>
      <BaseChart :option="option" height="420px" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import { dashboardApi, type DashboardCreditCategory } from '@/api/dashboard'

const loading = ref(false)
const rows = ref<DashboardCreditCategory[]>([])

const option = computed<EChartsOption>(() => ({
  grid: { left: 10, right: 40, top: 20, bottom: 20, containLabel: true },
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  xAxis: { type: 'value', name: '学分', splitLine: { lineStyle: { color: '#eef2fb' } } },
  yAxis: {
    type: 'category',
    inverse: true,
    data: rows.value.map((item) => item.categoryName),
    axisLabel: { width: 180, overflow: 'truncate' }
  },
  series: [
    {
      type: 'bar',
      barWidth: 16,
      label: { show: true, position: 'right', formatter: '{c}' },
      itemStyle: {
        borderRadius: [0, 8, 8, 0],
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 1,
          y2: 0,
          colorStops: [
            { offset: 0, color: '#2f6bff' },
            { offset: 1, color: '#14b8d4' }
          ]
        }
      },
      data: rows.value.map((item) => Number(item.earnedCredits))
    }
  ]
}))

async function load() {
  loading.value = true
  try {
    rows.value = await dashboardApi.creditStructure()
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