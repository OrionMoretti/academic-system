<template>
  <div class="page page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的课表</h2>
        <p class="page-subtitle">
          按学期与教学周查看已选课程安排，支持切换周次与导出课表 CSV 文件。
        </p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" :loading="exporting" @click="handleExport">导出课表</el-button>
      </div>
    </div>

    <div class="toolbar">
      <el-select v-model="termId" class="term-select" placeholder="选择学期" @change="handleTermChange">
        <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-button :disabled="weekNo <= 1" @click="changeWeek(-1)">上一周</el-button>
      <el-select v-model="weekNo" class="week-select" @change="load">
        <el-option v-for="week in weekOptions" :key="week" :label="`第 ${week} 周`" :value="week" />
      </el-select>
      <el-button :disabled="weekNo >= totalWeeks" @click="changeWeek(1)">下一周</el-button>
      <el-button v-if="hasCurrentTermWeek" text type="primary" @click="goCurrentWeek">回到本周</el-button>
      <span class="muted">共 {{ totalWeeks }} 教学周 · 本周 {{ items.length }} 门课程</span>
    </div>

    <el-card class="section-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>
            第 {{ weekNo }} 周课表
            <span v-if="selectedTermLabel" class="muted"> · {{ selectedTermLabel }}</span>
          </span>
          <span class="muted">灰色斜线区为单双周 / 分段周过滤后的空档</span>
        </div>
      </template>

      <div class="week-grid" v-loading="loading">
        <div class="grid-corner">节次</div>
        <div
          v-for="day in dayList"
          :key="day.value"
          class="day-head"
          :class="{ 'is-today': isToday(day.value) }"
        >
          <span class="day-name">{{ day.label }}</span>
          <small v-if="isToday(day.value)">今天</small>
        </div>

        <div
          v-for="section in SECTION_COUNT"
          :key="`label-${section}`"
          class="section-label"
          :style="{ gridColumn: '1', gridRow: String(section + 1) }"
        >
          {{ section }}
        </div>

        <div
          v-for="cell in slotCells"
          :key="`cell-${cell.day}-${cell.section}`"
          class="slot-cell"
          :class="{ 'is-today': isToday(cell.day) }"
        />

        <div
          v-for="block in blocks"
          :key="block.key"
          class="course-block"
          :class="block.blockClass"
          :style="blockStyle(block)"
          :title="blockTitle(block.item)"
        >
          <div class="block-name">{{ block.item.courseName || block.item.classCode || '未命名课程' }}</div>
          <div v-if="block.span > 1" class="block-meta">{{ block.item.teacher || '教师待定' }}</div>
          <div v-if="block.span > 1" class="block-meta">{{ block.item.classroom || '教室待定' }}</div>
          <div v-if="block.span > 2" class="block-meta">{{ weekText(block.item) }}</div>
        </div>
      </div>

      <el-empty v-if="items.length === 0 && !loading" description="本周暂无课程安排" :image-size="70" />

      <div class="legend">
        <span class="muted">当前查看：{{ selectedTermLabel || '本学期' }} 第 {{ weekNo }} 周</span>
        <span class="muted">课表数据来源：选课结果（仅显示已中签 / 已选中的课程）</span>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import type { CSSProperties } from 'vue'
import { ElMessage } from 'element-plus'
import {
  exportTimetable,
  fetchWeekTimetable,
  saveBlob,
  type TimetableItem
} from '@/api/enrollment'
import { fetchCurrentTerm, fetchOptions, type BaseOption, type CurrentTerm } from '@/api/base'

const SECTION_COUNT = 12
const dayList = [
  { value: 1, label: '周一' },
  { value: 2, label: '周二' },
  { value: 3, label: '周三' },
  { value: 4, label: '周四' },
  { value: 5, label: '周五' },
  { value: 6, label: '周六' },
  { value: 7, label: '周日' }
]
const palette = ['block-blue', 'block-cyan', 'block-purple', 'block-green', 'block-orange', 'block-rose']

interface CourseBlock {
  key: string
  item: TimetableItem
  column: number
  rowStart: number
  span: number
  blockClass: string
}

interface GridCell {
  day: number
  section: number
}

const termOptions = ref<BaseOption[]>([])
const termId = ref('')
const weekNo = ref(1)
const totalWeeks = ref(20)
const items = ref<TimetableItem[]>([])
const termName = ref('')
const loading = ref(false)
const exporting = ref(false)
const currentTerm = ref<CurrentTerm | null>(null)
const currentWeek = ref(1)

const weekOptions = computed(() => Array.from({ length: totalWeeks.value }, (_, index) => index + 1))
const selectedTermLabel = computed(
  () => termName.value || termOptions.value.find((item) => item.id === termId.value)?.name || ''
)
const hasCurrentTermWeek = computed(
  () => currentTerm.value !== null && currentTerm.value.id === termId.value
)

const slotCells: GridCell[] = (() => {
  const cells: GridCell[] = []
  for (let section = 1; section <= SECTION_COUNT; section += 1) {
    for (let day = 1; day <= 7; day += 1) {
      cells.push({ day, section })
    }
  }
  return cells
})()

const blocks = computed<CourseBlock[]>(() =>
  items.value.map((item, index) => {
    const day = clamp(item.dayOfWeek || 1, 1, 7)
    const start = clamp(item.sectionStart || 1, 1, SECTION_COUNT)
    const end = clamp(item.sectionEnd || start, start, SECTION_COUNT)
    return {
      key: `${item.classId || item.courseName || 'course'}-${day}-${start}-${index}`,
      item,
      column: day + 1,
      rowStart: start + 1,
      span: end - start + 1,
      blockClass: palette[courseColorIndex(item)]
    }
  })
)

function clamp(value: number, min: number, max: number): number {
  return Math.min(Math.max(value, min), max)
}

function courseColorIndex(item: TimetableItem): number {
  const text = item.classId || item.courseName || item.classCode || 'course'
  let hash = 0
  for (let index = 0; index < text.length; index += 1) {
    hash = (hash * 31 + text.charCodeAt(index)) % 997
  }
  return hash % palette.length
}

function blockStyle(block: CourseBlock): CSSProperties {
  return {
    gridColumn: String(block.column),
    gridRow: `${block.rowStart} / span ${block.span}`
  }
}

function blockTitle(item: TimetableItem): string {
  return [item.courseName, item.teacher, item.classroom, weekText(item)].filter(Boolean).join(' · ')
}

function weekText(item: TimetableItem): string {
  const range = `第${item.weekStart}-${item.weekEnd}周`
  const pattern = (item.weekPattern || 'ALL').toUpperCase()
  if (pattern === 'ODD') return `${range}（单周）`
  if (pattern === 'EVEN') return `${range}（双周）`
  return range
}

function computeCurrentWeek(): number {
  const term = currentTerm.value
  if (!term || !term.startDate) return 1
  const start = new Date(String(term.startDate).replace(' ', 'T'))
  if (Number.isNaN(start.getTime())) return 1
  const days = Math.floor((Date.now() - start.getTime()) / 86400000)
  return clamp(Math.floor(days / 7) + 1, 1, totalWeeks.value)
}

function isToday(day: number): boolean {
  if (!hasCurrentTermWeek.value) return false
  const jsDay = new Date().getDay()
  const today = jsDay === 0 ? 7 : jsDay
  return day === today && weekNo.value === currentWeek.value
}

async function load(): Promise<void> {
  if (!termId.value) {
    items.value = []
    return
  }
  loading.value = true
  try {
    const record = await fetchWeekTimetable({ termId: termId.value, weekNo: weekNo.value })
    items.value = record.items
    termName.value = record.termName
    const maxWeekEnd = record.items.reduce((max, item) => Math.max(max, item.weekEnd || 0), 0)
    if (maxWeekEnd > totalWeeks.value) {
      totalWeeks.value = maxWeekEnd
    }
  } catch {
    items.value = []
  } finally {
    loading.value = false
  }
}

function handleTermChange(): void {
  weekNo.value = hasCurrentTermWeek.value ? currentWeek.value : 1
  termName.value = ''
  void load()
}

function changeWeek(delta: number): void {
  weekNo.value = clamp(weekNo.value + delta, 1, totalWeeks.value)
  void load()
}

function goCurrentWeek(): void {
  weekNo.value = currentWeek.value
  void load()
}

async function handleExport(): Promise<void> {
  if (!termId.value) {
    ElMessage.warning('请先选择要导出的学期')
    return
  }
  exporting.value = true
  try {
    const blob = await exportTimetable({ termId: termId.value })
    saveBlob(blob, `我的课表-${selectedTermLabel.value || '本学期'}.csv`)
    ElMessage.success('课表已导出为 CSV 文件')
  } catch {
    // 错误提示由 HTTP 拦截器统一处理
  } finally {
    exporting.value = false
  }
}

async function init(): Promise<void> {
  try {
    termOptions.value = await fetchOptions('term')
  } catch {
    termOptions.value = []
  }
  try {
    currentTerm.value = await fetchCurrentTerm()
    const teachingWeeks = Number(currentTerm.value.teachingWeeks || 0)
    totalWeeks.value = teachingWeeks > 0 ? teachingWeeks : 20
    if (currentTerm.value.id) {
      termId.value = currentTerm.value.id
      currentWeek.value = computeCurrentWeek()
      weekNo.value = currentWeek.value
    } else if (termOptions.value.length > 0) {
      termId.value = termOptions.value[0].id
    }
  } catch {
    currentTerm.value = null
    if (termOptions.value.length > 0) {
      termId.value = termOptions.value[0].id
    }
  }
  await load()
}

onMounted(() => {
  void init()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  gap: 10px;
}

.term-select {
  width: 230px;
}

.week-select {
  width: 130px;
}

.week-grid {
  display: grid;
  grid-template-columns: 64px repeat(7, minmax(0, 1fr));
  grid-template-rows: 46px repeat(12, 62px);
  border: 1px solid var(--jwc-border);
  border-radius: 14px;
  overflow: hidden;
  background: #ffffff;
}

.grid-corner {
  grid-column: 1;
  grid-row: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: var(--jwc-muted);
  background: #f7f9ff;
  border-right: 1px solid var(--jwc-border);
  border-bottom: 1px solid var(--jwc-border);
}

.day-head {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  background: #f7f9ff;
  border-bottom: 1px solid var(--jwc-border);
  border-left: 1px solid var(--jwc-border);
  font-size: 13px;
  font-weight: 600;
  color: var(--jwc-ink);
}

.day-head.is-today {
  background: linear-gradient(135deg, rgba(47, 107, 255, 0.14), rgba(20, 184, 212, 0.12));
  color: var(--jwc-brand-deep);
}

.day-head small {
  font-size: 11px;
  font-weight: 500;
  color: var(--jwc-brand);
}

.section-label {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: var(--jwc-muted);
  background: #fbfcff;
  border-right: 1px solid var(--jwc-border);
  border-bottom: 1px dashed var(--jwc-border);
}

.slot-cell {
  border-left: 1px solid var(--jwc-border);
  border-bottom: 1px dashed var(--jwc-border);
  background: rgba(243, 246, 253, 0.35);
}

.slot-cell.is-today {
  background: rgba(47, 107, 255, 0.06);
}

.course-block {
  z-index: 2;
  margin: 3px;
  padding: 6px 8px;
  border-radius: 10px;
  color: #ffffff;
  overflow: hidden;
  box-shadow: 0 8px 18px rgba(20, 33, 61, 0.16);
  cursor: default;
}

.block-name {
  display: -webkit-box;
  overflow: hidden;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.35;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.block-meta {
  margin-top: 2px;
  overflow: hidden;
  font-size: 11px;
  line-height: 1.3;
  white-space: nowrap;
  text-overflow: ellipsis;
  opacity: 0.92;
}

.block-blue {
  background: linear-gradient(135deg, #2f6bff, #4f8cff);
}

.block-cyan {
  background: linear-gradient(135deg, #0e93a8, #22c8d8);
}

.block-purple {
  background: linear-gradient(135deg, #6d5ce7, #8f7cf6);
}

.block-green {
  background: linear-gradient(135deg, #0f9f6e, #34c38f);
}

.block-orange {
  background: linear-gradient(135deg, #d9822b, #f4a259);
}

.block-rose {
  background: linear-gradient(135deg, #d94f70, #ee7a96);
}

.legend {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 12px;
  margin-top: 14px;
}

@media (max-width: 900px) {
  .term-select,
  .week-select {
    width: 100%;
  }

  .week-grid {
    grid-template-columns: 48px repeat(7, minmax(64px, 1fr));
    overflow-x: auto;
  }
}
</style>