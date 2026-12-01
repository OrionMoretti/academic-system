<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">选课热度</h2>
        <p class="page-subtitle">按教学班已选人数排序，辅助判断课程受欢迎程度与容量使用情况。</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-card shadow="never" class="chart-card">
      <template #header><span>TOP 8 教学班</span></template>
      <BaseChart :option="option" height="360px" />
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="classCode" label="教学班" min-width="220" />
        <el-table-column prop="courseName" label="课程" min-width="180" />
        <el-table-column prop="capacity" label="容量" width="90" />
        <el-table-column prop="selectedCount" label="已选" width="90" />
        <el-table-column label="使用率" width="180">
          <template #default="{ row }">
            <el-progress :percentage="Number(row.rate)" :stroke-width="8" color="#2f6bff" />
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import { dashboardApi, type DashboardHeat } from '@/api/dashboard'

const loading = ref(false)
const rows = ref<DashboardHeat[]>([])

const option = computed<EChartsOption>(() => ({
  grid: { left: 10, right: 30, top: 10, bottom: 20, containLabel: true },
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  xAxis: { type: 'value', name: '已选人数', splitLine: { lineStyle: { color: '#eef2fb' } } },
  yAxis: {
    type: 'category',
    inverse: true,
    data: rows.value.map((item) => item.courseName || item.classCode),
    axisLabel: { width: 140, overflow: 'truncate' }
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
      data: rows.value.map((item) => Number(item.selectedCount))
    }
  ]
}))

async function load() {
  loading.value = true
  try {
    rows.value = await dashboardApi.selectionHeat(8)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.chart-card,
.table-card {
  border-radius: var(--jwc-radius);
}
.table-card {
  margin-top: 16px;
}
</style>