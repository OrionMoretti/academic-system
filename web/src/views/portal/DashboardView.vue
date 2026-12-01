<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的看板</h2>
        <p class="page-subtitle">汇总学业与教学关键指标，数据按当前登录身份实时统计。</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">{{ isStudent ? '累计 GPA' : '当前学期教学班' }}</div>
        <div class="stat-value">{{ isStudent ? (overview.gpa ?? '—') : overview.classCount }}</div>
        <div class="stat-hint">{{ overview.currentTermName || '当前学期' }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">{{ isStudent ? '已修学分' : '授课学生数' }}</div>
        <div class="stat-value">{{ isStudent ? overview.earnedCredits : overview.studentCount }}</div>
        <div class="stat-hint">{{ isStudent ? '已获得学分' : '当前学期合计' }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">{{ isStudent ? '在修学分' : '总学时' }}</div>
        <div class="stat-value">{{ isStudent ? overview.studyingCredits : overview.totalHours }}</div>
        <div class="stat-hint">{{ isStudent ? '当前学期已选' : '当前学期合计' }}</div>
      </div>
      <div class="stat-card danger">
        <div class="stat-label">{{ isStudent ? '学分缺口' : '师生服务' }}</div>
        <div class="stat-value">{{ isStudent ? overview.gapCredits : '—' }}</div>
        <div class="stat-hint">{{ isStudent ? `活跃预警 ${overview.activeWarnings} 条` : '课表与调停课在教师首页' }}</div>
      </div>
    </div>

    <template v-if="isStudent">
      <el-row :gutter="16" class="chart-row">
        <el-col :xs="24" :lg="14">
          <el-card shadow="never" class="chart-card">
            <template #header><span>GPA 趋势</span></template>
            <BaseChart :option="gpaOption" height="280px" />
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="10">
          <el-card shadow="never" class="chart-card">
            <template #header><span>成绩分布</span></template>
            <BaseChart :option="gradeOption" height="280px" />
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16" class="chart-row">
        <el-col :xs="24" :lg="12">
          <el-card shadow="never" class="chart-card">
            <template #header><span>学分构成</span></template>
            <BaseChart :option="creditOption" height="300px" />
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="12">
          <el-card shadow="never" class="chart-card">
            <template #header><span>我的预警</span></template>
            <div v-if="warnings.recent.length === 0" class="empty-tip">当前没有活跃预警，继续保持。</div>
            <el-table v-else :data="warnings.recent" size="small">
              <el-table-column label="级别" width="120">
                <template #default="{ row }">{{ levelLabel(row.level) }}</template>
              </el-table-column>
              <el-table-column prop="termName" label="学期" width="120" />
              <el-table-column prop="gpa" label="GPA" width="70" />
              <el-table-column prop="failedCredits" label="不及格学分" width="100" />
            </el-table>
          </el-card>
        </el-col>
      </el-row>
    </template>

    <el-card v-else shadow="never" class="chart-card teacher-tip">
      <template #header><span>教师看板说明</span></template>
      <p>当前统计覆盖本人当前学期教学班、授课学生与总学时；成绩录入、调停课与监考安排请前往对应功能页。</p>
      <el-button type="primary" plain @click="router.push('/portal/teacher-home')">返回教师首页</el-button>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { EChartsOption } from 'echarts'
import BaseChart from '@/components/BaseChart.vue'
import { useAuthStore } from '@/stores/auth'
import {
  portalDashboardApi,
  type DashboardBucket,
  type DashboardCreditCategory,
  type DashboardGpaPoint,
  type DashboardPortalOverview,
  type DashboardWarningSummary
} from '@/api/dashboard'

const auth = useAuthStore()
const router = useRouter()
const isStudent = computed(() => auth.user?.userType === 'STUDENT')

const loading = ref(false)
const overview = ref<DashboardPortalOverview>({
  userType: 'STUDENT',
  gpa: null,
  earnedCredits: 0,
  studyingCredits: 0,
  recognizedCredits: 0,
  gapCredits: 0,
  activeWarnings: 0,
  classCount: 0,
  studentCount: 0,
  totalHours: 0,
  currentTermName: ''
})
const gpaPoints = ref<DashboardGpaPoint[]>([])
const gradeRows = ref<DashboardBucket[]>([])
const creditRows = ref<DashboardCreditCategory[]>([])
const warnings = ref<DashboardWarningSummary>({ total: 0, byLevel: [], byType: [], recent: [] })

const LEVEL_LABELS: Record<string, string> = {
  SEMESTER: '学期成绩警告',
  YEAR: '学年学业危机',
  TWO_YEAR: '两学年学业危机'
}
function levelLabel(value?: string) {
  return (value && LEVEL_LABELS[value]) || value || '未知'
}

const gpaOption = computed<EChartsOption>(() => ({
  grid: { left: 10, right: 20, top: 30, bottom: 20, containLabel: true },
  tooltip: { trigger: 'axis' },
  xAxis: { type: 'category', data: gpaPoints.value.map((item) => item.termName), boundaryGap: false },
  yAxis: { type: 'value', min: 0, max: 5, splitLine: { lineStyle: { color: '#eef2fb' } } },
  series: [
    {
      type: 'line',
      smooth: true,
      symbolSize: 8,
      data: gpaPoints.value.map((item) => (item.gpa === null ? null : Number(item.gpa))),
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
            { offset: 0, color: 'rgba(47,107,255,.26)' },
            { offset: 1, color: 'rgba(47,107,255,.02)' }
          ]
        }
      }
    }
  ]
}))

const gradeOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'item' },
  legend: { bottom: 0, icon: 'circle' },
  series: [
    {
      type: 'pie',
      radius: ['42%', '68%'],
      center: ['50%', '44%'],
      itemStyle: { borderRadius: 8, borderColor: '#fff', borderWidth: 3 },
      label: { formatter: '{b}\n{c} 门' },
      data: gradeRows.value.map((item) => ({ name: item.label, value: Number(item.count) }))
    }
  ]
}))

const creditOption = computed<EChartsOption>(() => ({
  grid: { left: 10, right: 24, top: 20, bottom: 20, containLabel: true },
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  xAxis: { type: 'value', name: '学分', splitLine: { lineStyle: { color: '#eef2fb' } } },
  yAxis: {
    type: 'category',
    inverse: true,
    data: creditRows.value.map((item) => item.categoryName),
    axisLabel: { width: 160, overflow: 'truncate' }
  },
  series: [
    {
      type: 'bar',
      barWidth: 14,
      data: creditRows.value.map((item) => Number(item.earnedCredits)),
      label: { show: true, position: 'right' },
      itemStyle: { color: '#2f6bff', borderRadius: [0, 7, 7, 0] }
    }
  ]
}))

async function load() {
  loading.value = true
  try {
    overview.value = await portalDashboardApi.overview()
    if (isStudent.value) {
      const [gpa, grades, credits, warningData] = await Promise.all([
        portalDashboardApi.gpaTrend(),
        portalDashboardApi.gradeDistribution(),
        portalDashboardApi.credits(),
        portalDashboardApi.warnings()
      ])
      gpaPoints.value = gpa
      gradeRows.value = grades
      creditRows.value = credits
      warnings.value = warningData
    }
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
.stat-card.danger .stat-value {
  color: #e5484d;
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
.chart-card {
  border-radius: var(--jwc-radius);
}
.empty-tip {
  padding: 36px 0;
  text-align: center;
  color: #8a99b5;
}
.teacher-tip {
  margin-top: 16px;
}
.teacher-tip p {
  color: var(--jwc-muted);
  line-height: 1.8;
}
@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>