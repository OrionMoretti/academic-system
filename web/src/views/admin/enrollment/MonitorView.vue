<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">选课监控</h2>
        <p class="page-subtitle">按轮次查看各教学班容量、已选人数、余量与热度，并下钻学生名单。</p>
      </div>
      <div class="heading-actions">
        <el-button :disabled="!roundId" @click="exportCsv">导出 CSV</el-button>
        <el-button type="primary" plain :loading="loading" @click="reload">刷新</el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="termId" placeholder="学期" clearable class="filter" @change="onTermChange">
          <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="roundId" placeholder="选课轮次" class="round-filter" @change="loadStatistics">
          <el-option v-for="item in roundOptions" :key="item.id" :label="roundLabel(item)" :value="item.id" />
        </el-select>
        <el-button type="primary" plain :loading="loading" @click="loadStatistics">查询</el-button>
      </div>

      <el-empty v-if="!roundId && !loading" description="请选择学期与选课轮次查看监控数据" />
      <template v-else>
        <div class="summary-grid">
          <div class="summary-item">
            <div class="label">开放教学班</div>
            <div class="value">{{ stats.classCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">总容量</div>
            <div class="value">{{ stats.totalCapacity }}</div>
          </div>
          <div class="summary-item">
            <div class="label">已选人数</div>
            <div class="value success">{{ stats.selectedCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">剩余名额</div>
            <div class="value primary">{{ stats.available }}</div>
          </div>
          <div class="summary-item">
            <div class="label">志愿/申请数</div>
            <div class="value">{{ stats.applyCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">候补人数</div>
            <div class="value danger">{{ stats.waitlistCount }}</div>
          </div>
        </div>

        <el-table v-loading="loading" :data="stats.classes" stripe>
          <el-table-column label="教学班" min-width="180">
            <template #default="{ row }">
              <div class="cell-title">{{ row.classCode || row.classId }}</div>
              <div class="cell-sub">{{ row.courseName }}</div>
            </template>
          </el-table-column>
          <el-table-column label="教师" prop="teacherNames" min-width="120">
            <template #default="{ row }">{{ row.teacherNames || '—' }}</template>
          </el-table-column>
          <el-table-column label="容量" prop="capacity" width="80" align="center" />
          <el-table-column label="已选" prop="selectedCount" width="80" align="center" />
          <el-table-column label="余量" width="80" align="center">
            <template #default="{ row }">
              <span :class="row.available > 0 ? 'success-text' : 'danger-text'">{{ row.available }}</span>
            </template>
          </el-table-column>
          <el-table-column label="预留" prop="reservedSeats" width="80" align="center" />
          <el-table-column label="志愿数" prop="applyCount" width="90" align="center" />
          <el-table-column label="候补" prop="waitlistCount" width="80" align="center" />
          <el-table-column label="热度" min-width="170">
            <template #default="{ row }">
              <div class="heat">
                <el-progress
                  :percentage="Math.min(100, row.heat)"
                  :stroke-width="8"
                  :show-text="false"
                  :status="row.heat >= 100 ? 'exception' : row.heat >= 80 ? 'warning' : undefined"
                />
                <span class="heat-value">{{ row.heat }}%</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="110" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openStudents(row)">学生名单</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!loading && stats.classes.length === 0" description="当前轮次暂无开放教学班数据" />
      </template>

      <div class="pager" v-if="stats.classes.length > 0">
        <span class="muted">共 {{ stats.classes.length }} 个教学班，按热度降序查看</span>
      </div>
    </el-card>

    <el-drawer v-model="studentsVisible" :title="`学生名单 · ${studentClass?.classCode || ''}`" size="760px" destroy-on-close>
      <div class="muted drawer-hint">
        {{ studentClass?.courseName || '' }} · 教师：{{ studentClass?.teacherNames || '—' }} · 已选
        {{ studentClass?.selectedCount ?? 0 }} / 容量 {{ studentClass?.capacity || '—' }}
      </div>
      <el-table v-loading="studentsLoading" :data="students" stripe size="small">
        <el-table-column label="学号" prop="studentNo" width="130" />
        <el-table-column label="姓名" prop="studentName" width="100" />
        <el-table-column label="行政班" prop="className" min-width="130">
          <template #default="{ row }">{{ row.className || '—' }}</template>
        </el-table-column>
        <el-table-column label="专业" prop="majorName" min-width="150">
          <template #default="{ row }">{{ row.majorName || '—' }}</template>
        </el-table-column>
        <el-table-column label="选课方式" prop="selectType" width="110">
          <template #default="{ row }">{{ row.selectType || '—' }}</template>
        </el-table-column>
        <el-table-column label="选课时间" prop="selectTime" min-width="160">
          <template #default="{ row }">{{ row.selectTime || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" prop="status" width="100">
          <template #default="{ row }">{{ row.status || '—' }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!studentsLoading && students.length === 0" description="该教学班暂无选课学生" />
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  fetchRoundStatistics,
  fetchRounds,
  roundStatusMeta,
  saveBlob,
  type RoundClassStat,
  type RoundRecord,
  type RoundStatistics
} from '@/api/enrollment'
import { fetchOptions, type BaseOption } from '@/api/base'
import { fetchClassStudents, type ClassStudentRow } from '@/api/teaching'

const loading = ref(false)
const termOptions = ref<BaseOption[]>([])
const termId = ref('')
const roundOptions = ref<RoundRecord[]>([])
const roundId = ref('')
const stats = reactive<RoundStatistics>(emptyStats())

const studentsVisible = ref(false)
const studentsLoading = ref(false)
const students = ref<ClassStudentRow[]>([])
const studentClass = ref<RoundClassStat | null>(null)

function emptyStats(): RoundStatistics {
  return {
    roundId: '',
    roundName: '',
    roundStatus: '',
    mode: '',
    classCount: 0,
    totalCapacity: 0,
    selectedCount: 0,
    available: 0,
    applyCount: 0,
    waitlistCount: 0,
    classes: []
  }
}

function roundLabel(row: RoundRecord): string {
  const meta = roundStatusMeta(row.status)
  return `${row.roundName || row.roundCode}（${meta.label}）`
}

async function loadRounds(): Promise<void> {
  const page = await fetchRounds({ pageNum: 1, pageSize: 100, termId: termId.value || undefined })
  roundOptions.value = page.records
  if (roundOptions.value.length === 0) {
    roundId.value = ''
    Object.assign(stats, emptyStats())
    return
  }
  const current = roundOptions.value.find((item) => item.id === roundId.value)
  if (!current) {
    const preferred =
      roundOptions.value.find((item) => item.status === 'RUNNING') ||
      roundOptions.value.find((item) => item.status === 'PUBLISHED') ||
      roundOptions.value[0]
    roundId.value = preferred.id
  }
  await loadStatistics()
}

async function loadStatistics(): Promise<void> {
  if (!roundId.value) {
    Object.assign(stats, emptyStats())
    return
  }
  loading.value = true
  try {
    const data = await fetchRoundStatistics(roundId.value)
    Object.assign(stats, data)
    stats.classes.sort((a, b) => b.heat - a.heat)
  } finally {
    loading.value = false
  }
}

async function onTermChange(): Promise<void> {
  roundId.value = ''
  try {
    await loadRounds()
  } catch {
    // http.ts 已统一提示。
  }
}

async function reload(): Promise<void> {
  try {
    await loadStatistics()
  } catch {
    // http.ts 已统一提示。
  }
}

async function openStudents(row: RoundClassStat): Promise<void> {
  studentClass.value = row
  students.value = []
  studentsVisible.value = true
  studentsLoading.value = true
  try {
    students.value = await fetchClassStudents(row.classId)
  } catch {
    students.value = []
  } finally {
    studentsLoading.value = false
  }
}

function csvCell(value: unknown): string {
  const text = String(value ?? '')
  return /[",\n]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text
}

function exportCsv(): void {
  if (!stats.classes.length) {
    ElMessage.warning('当前轮次暂无可导出的教学班数据')
    return
  }
  const header = ['班号', '课程', '教师', '容量', '已选', '余量', '预留', '志愿数', '候补', '热度%']
  const lines = [header.join(',')]
  for (const row of stats.classes) {
    lines.push(
      [
        row.classCode || row.classId,
        row.courseName,
        row.teacherNames,
        row.capacity,
        row.selectedCount,
        row.available,
        row.reservedSeats,
        row.applyCount,
        row.waitlistCount,
        row.heat
      ]
        .map(csvCell)
        .join(',')
    )
  }
  const blob = new Blob([`\ufeff${lines.join('\n')}`], { type: 'text/csv;charset=utf-8' })
  const roundName = stats.roundName || '选课轮次'
  saveBlob(blob, `${roundName}-选课监控-${new Date().toISOString().slice(0, 10)}.csv`)
  ElMessage.success('CSV 已生成')
}

onMounted(async () => {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
  try {
    await loadRounds()
  } catch {
    // http.ts 已统一提示。
  }
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 34px;
}

.heading-actions {
  display: flex;
  gap: 10px;
}

.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.filters {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.filter {
  width: 180px;
}

.round-filter {
  width: 260px;
}

.summary-grid {
  margin-bottom: 16px;
}

.cell-title {
  font-weight: 600;
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.success-text {
  color: var(--jwc-success, #16a34a);
  font-weight: 600;
}

.danger-text {
  color: #dc2626;
  font-weight: 600;
}

.heat {
  display: flex;
  align-items: center;
  gap: 10px;
}

.heat :deep(.el-progress) {
  flex: 1;
}

.heat-value {
  width: 46px;
  text-align: right;
  font-size: 12px;
  color: var(--jwc-muted);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
  font-size: 12px;
}

.drawer-hint {
  margin-bottom: 12px;
}
</style>