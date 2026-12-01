<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">学业预警</h2>
        <p class="page-subtitle">按预警级别与类型统计，并查看最近产生的预警记录。</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">活跃预警</div>
        <div class="stat-value">{{ summary.total }}</div>
      </div>
      <div class="stat-card" v-for="item in summary.byLevel" :key="item.label">
        <div class="stat-label">{{ levelLabel(item.label) }}</div>
        <div class="stat-value">{{ item.count }}</div>
        <div class="stat-hint">占比 {{ item.ratio }}%</div>
      </div>
    </div>

    <el-row :gutter="16" class="chart-row">
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="chart-card">
          <template #header><span>按预警级别</span></template>
          <BaseChart :option="levelOption" height="260px" />
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="chart-card">
          <template #header><span>按预警类型</span></template>
          <BaseChart :option="typeOption" height="260px" />
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="table-card">
      <template #header><span>最近预警记录</span></template>
      <el-table v-loading="loading" :data="summary.recent" stripe>
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="studentName" label="姓名" width="100" />
        <el-table-column label="类型" width="130">
          <template #default="{ row }">{{ typeLabel(row.warnType) }}</template>
        </el-table-column>
        <el-table-column label="级别" width="130">
          <template #default="{ row }">{{ levelLabel(row.level) }}</template>
        </el-table-column>
        <el-table-column prop="academicYear" label="学年" width="120" />
        <el-table-column prop="termName" label="学期" width="130" />
        <el-table-column prop="gpa" label="GPA" width="80" />
        <el-table-column prop="failedCredits" label="不及格学分" width="100" />
        <el-table-column prop="createTime" label="产生时间" min-width="160" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import { dashboardApi, type DashboardWarningSummary } from '@/api/dashboard'

const loading = ref(false)
const summary = ref<DashboardWarningSummary>({ total: 0, byLevel: [], byType: [], recent: [] })

const LEVEL_LABELS: Record<string, string> = {
  SEMESTER: '学期成绩警告',
  YEAR: '学年学业危机',
  TWO_YEAR: '两学年学业危机'
}
const TYPE_LABELS: Record<string, string> = {
  SCORE_WARNING: '成绩警告',
  ACADEMIC_CRISIS: '学业危机'
}

function levelLabel(value?: string) {
  return (value && LEVEL_LABELS[value]) || value || '未知'
}
function typeLabel(value?: string) {
  return (value && TYPE_LABELS[value]) || value || '未知'
}

function pieOption(items: { label: string; count: string | number }[]): EChartsOption {
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, icon: 'circle' },
    series: [
      {
        type: 'pie',
        radius: ['42%', '68%'],
        center: ['50%', '44%'],
        itemStyle: { borderRadius: 8, borderColor: '#fff', borderWidth: 3 },
        label: { formatter: '{b}\n{c} 人' },
        data: items.map((item) => ({ name: levelLabel(item.label), value: Number(item.count) }))
      }
    ]
  }
}

const levelOption = computed(() => pieOption(summary.value.byLevel))
const typeOption = computed(() =>
  pieOption(summary.value.byType.map((item) => ({ label: typeLabel(item.label), count: item.count })))
)

async function load() {
  loading.value = true
  try {
    summary.value = await dashboardApi.warnings()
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
.stat-hint {
  color: #9aa8c2;
  font-size: 12px;
}
.chart-row {
  margin-top: 16px;
}
.chart-card,
.table-card {
  border-radius: var(--jwc-radius);
}
.table-card {
  margin-top: 16px;
}
@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>