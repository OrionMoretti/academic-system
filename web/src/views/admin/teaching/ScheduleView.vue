<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">排课工作台</h2>
        <p class="page-subtitle">按学期维护教学班课表，支持冲突检测、自动排课预览与发布控制。</p>
      </div>
    </div>

    <el-card class="panel toolbar-panel" shadow="never">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-select v-model="termId" placeholder="选择学期" class="term-select" @change="handleTermChange">
            <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
          <el-select v-model="week" class="week-select" placeholder="教学周">
            <el-option v-for="item in weekOptions" :key="item.week" :label="item.label" :value="item.week" />
          </el-select>
          <el-tag v-if="publishInfo" :type="publishInfo.publishedCount > 0 ? 'success' : 'info'" effect="light">
            {{ publishInfo.publishedCount > 0 ? '已发布' : '未发布' }}
          </el-tag>
          <span v-if="publishInfo" class="muted publish-meta">
            共 {{ publishInfo.totalCount }} 条 · 已发布 {{ publishInfo.publishedCount }} · 草稿 {{ publishInfo.draftCount }} ·
            未排班级 {{ publishInfo.unplannedClassCount }}
          </span>
        </div>
        <div class="toolbar-right">
          <el-button :disabled="!termId" type="primary" @click="openNewSchedule">新增排课</el-button>
          <el-button :disabled="!termId" @click="autoVisible = true">自动排课</el-button>
          <el-button :disabled="!termId" :loading="publishing" type="success" plain @click="publishAll">发布</el-button>
          <el-button :disabled="!termId" :loading="publishing" @click="unpublishAll">撤回发布</el-button>
          <el-button :disabled="!termId" :loading="exporting" @click="exportCsv">导出 CSV</el-button>
          <el-button :disabled="!termId" @click="refresh">刷新</el-button>
        </div>
      </div>
    </el-card>

    <div class="schedule-layout">
      <el-card class="panel side-panel" shadow="never">
        <template #header>
          <div class="panel-head">
            <span>未排班级</span>
            <el-tag size="small" type="warning" effect="light">{{ filteredUnplanned.length }}</el-tag>
          </div>
        </template>
        <el-input v-model="unplannedKeyword" class="unplanned-search" placeholder="搜索班级 / 课程" clearable />
        <div v-loading="classesLoading" class="unplanned-list">
          <div
            v-for="item in filteredUnplanned"
            :key="item.id"
            class="unplanned-item"
            @click="openScheduleForClass(item)"
          >
            <div class="unplanned-title">{{ item.className || item.classCode }}</div>
            <div class="unplanned-sub">{{ item.courseName || '-' }} · 容量 {{ item.capacity || '-' }}</div>
          </div>
          <el-empty
            v-if="!classesLoading && filteredUnplanned.length === 0"
            :description="termId ? '当前学期所有教学班均已排课' : '请先选择学期'"
            :image-size="70"
          />
        </div>
      </el-card>

      <el-card class="panel grid-panel" shadow="never">
        <WeekGrid
          :entries="gridEntries"
          :time-slots="timeSlots"
          :week="week"
          :loading="schedulesLoading"
          @entry-click="selectSchedule"
          @cell-click="handleCellClick"
        />
      </el-card>

      <el-card class="panel detail-panel" shadow="never">
        <template #header>
          <div class="panel-head">
            <span>排课详情</span>
            <div v-if="selectedSchedule" class="detail-actions">
              <el-button link type="primary" @click="editSelected">编辑</el-button>
              <el-button link type="danger" @click="removeSelected">删除</el-button>
            </div>
          </div>
        </template>
        <template v-if="selectedSchedule">
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="课程">{{ selectedSchedule.courseName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="教学班">
              {{ selectedSchedule.className || selectedSchedule.classCode || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="教师">{{ selectedSchedule.teacherNames || '-' }}</el-descriptions-item>
            <el-descriptions-item label="教室">{{ selectedSchedule.classroomName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="时间">
              {{ WEEKDAY_LABELS[(selectedSchedule.dayOfWeek || 1) - 1] }} 第
              {{ selectedSchedule.sectionStart }}-{{ selectedSchedule.sectionEnd }} 节
            </el-descriptions-item>
            <el-descriptions-item label="周次">
              {{ weekText(selectedSchedule.weekStart, selectedSchedule.weekEnd, selectedSchedule.weekPattern) }}
            </el-descriptions-item>
            <el-descriptions-item label="类型">
              {{ scheduleType(selectedSchedule.scheduleType).label }}
            </el-descriptions-item>
            <el-descriptions-item label="发布状态">
              <el-tag :type="publishStatus(selectedSchedule.publishStatus).type" effect="light">
                {{ publishStatus(selectedSchedule.publishStatus).label }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="备注">{{ selectedSchedule.remark || '-' }}</el-descriptions-item>
          </el-descriptions>

          <div class="conflict-head">冲突检测</div>
          <div v-if="conflictLoading" class="muted">检测中…</div>
          <el-alert
            v-else-if="conflicts.length > 0"
            type="error"
            :closable="false"
            show-icon
            :title="`检测到 ${conflicts.length} 处冲突`"
          >
            <ul class="conflict-list">
              <li v-for="(item, index) in conflicts" :key="index">
                【{{ conflictType(item.type).label }}】{{ item.message || item.resourceName }}
              </li>
            </ul>
          </el-alert>
          <el-alert v-else type="success" :closable="false" show-icon title="未发现排课冲突" />
        </template>
        <el-empty v-else description="点击课表格子或左侧未排班级开始排课" :image-size="80" />
      </el-card>
    </div>

    <ScheduleEditorDialog
      v-model="editorVisible"
      :term-id="termId"
      :schedule="editorSchedule"
      :default-slot="defaultSlot"
      :default-class-id="defaultClassId"
      :class-options="classOptions"
      :time-slots="timeSlots"
      :classrooms="classrooms"
      :max-week="maxWeek"
      @saved="handleEditorSaved"
    />

    <el-drawer v-model="autoVisible" title="自动排课" size="960px" destroy-on-close>
      <AutoSchedulePanel
        ref="autoPanelRef"
        :term-id="termId"
        :class-options="classOptions"
        :time-slots="timeSlots"
        :max-week="maxWeek"
        @committed="handleAutoCommitted"
      />
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  fetchBaseAll,
  fetchCurrentTerm,
  fetchOptions,
  type BaseOption,
  type CurrentTerm
} from '@/api/base'
import {
  deleteSchedule,
  detectScheduleConflicts,
  exportSchedules,
  fetchSchedulePublishStatus,
  fetchSchedules,
  fetchTeachingClassOptions,
  fetchTeachingClasses,
  fetchTermWeeks,
  normalizeClassroomOption,
  normalizeTimeSlot,
  publishSchedules,
  unpublishSchedules,
  type ClassroomOption,
  type ScheduleConflict,
  type SchedulePublishStatus,
  type ScheduleRow,
  type TeachingClassOption,
  type TeachingClassRow,
  type TeachingTimeSlot,
  type TermWeekSpan
} from '@/api/teaching'
import WeekGrid, { type WeekGridEntry } from '@/components/teaching/WeekGrid.vue'
import ScheduleEditorDialog from '@/components/teaching/ScheduleEditorDialog.vue'
import AutoSchedulePanel from '@/components/teaching/AutoSchedulePanel.vue'
import {
  WEEKDAY_LABELS,
  conflictType,
  conflictType as conflictLabel,
  publishStatus,
  scheduleType,
  weekText
} from '@/utils/teachingLabels'

const termOptions = ref<BaseOption[]>([])
const termId = ref('')
const currentTerm = ref<CurrentTerm | null>(null)
const week = ref(1)
const weeks = ref<TermWeekSpan[]>([])
const timeSlots = ref<TeachingTimeSlot[]>([])
const classrooms = ref<ClassroomOption[]>([])
const classOptions = ref<TeachingClassOption[]>([])

const schedules = ref<ScheduleRow[]>([])
const schedulesLoading = ref(false)
const unplanned = ref<TeachingClassRow[]>([])
const classesLoading = ref(false)
const unplannedKeyword = ref('')

const publishInfo = ref<SchedulePublishStatus | null>(null)
const publishing = ref(false)
const exporting = ref(false)

const selectedSchedule = ref<ScheduleRow | null>(null)
const conflicts = ref<ScheduleConflict[]>([])
const conflictLoading = ref(false)

const editorVisible = ref(false)
const editorSchedule = ref<ScheduleRow | null>(null)
const defaultSlot = ref<{ dayOfWeek: number; section: number; timeSlotId: string } | null>(null)
const defaultClassId = ref('')
const autoVisible = ref(false)
const autoPanelRef = ref<InstanceType<typeof AutoSchedulePanel> | null>(null)

const maxWeek = computed(() => {
  if (weeks.value.length > 0) return weeks.value.length
  const teachingWeeks = Number(currentTerm.value?.teachingWeeks ?? 0)
  return teachingWeeks > 0 ? teachingWeeks : 20
})

const weekOptions = computed(() => {
  if (weeks.value.length > 0) {
    return weeks.value.map((item) => ({
      week: item.week,
      label: item.startDate ? `第${item.week}周 ${item.startDate.slice(5)}~` : `第${item.week}周`
    }))
  }
  return Array.from({ length: maxWeek.value }, (_, index) => ({
    week: index + 1,
    label: `第${index + 1}周`
  }))
})

const filteredUnplanned = computed(() => {
  const keyword = unplannedKeyword.value.trim()
  if (!keyword) return unplanned.value
  return unplanned.value.filter((item) =>
    `${item.className} ${item.classCode} ${item.courseName}`.includes(keyword)
  )
})

function slotFor(schedule: ScheduleRow): TeachingTimeSlot | undefined {
  return timeSlots.value.find((slot) => slot.id === schedule.timeSlotId)
}

const gridEntries = computed<WeekGridEntry[]>(() =>
  schedules.value.map((schedule) => {
    const slot = slotFor(schedule)
    const dayOfWeek = schedule.dayOfWeek || slot?.dayOfWeek || 1
    const sectionStart = schedule.sectionStart || slot?.sectionStart || 1
    const sectionEnd = schedule.sectionEnd || slot?.sectionEnd || sectionStart
    return {
      id: schedule.id,
      dayOfWeek,
      sectionStart,
      sectionEnd,
      title: schedule.courseName || schedule.className || '未命名课程',
      subtitle: [schedule.className, schedule.classroomName].filter(Boolean).join(' · '),
      meta: schedule.teacherNames || slot?.startTime || '',
      tone: entryTone(schedule),
      weekStart: schedule.weekStart || 1,
      weekEnd: schedule.weekEnd || maxWeek.value,
      weekPattern: schedule.weekPattern || 'ALL'
    }
  })
)

function entryTone(schedule: ScheduleRow): WeekGridEntry['tone'] {
  if (schedule.publishStatus === 'DRAFT') return 'draft'
  if (schedule.scheduleType === 'LAB') return 'lab'
  if (schedule.scheduleType === 'EXAM') return 'exam'
  return 'theory'
}

function guessDefaultWeek(): number {
  const start = currentTerm.value?.startDate
  if (!start) return 1
  const startTime = new Date(`${start.slice(0, 10)}T00:00:00`).getTime()
  if (Number.isNaN(startTime)) return 1
  const diff = Math.floor((Date.now() - startTime) / (7 * 24 * 3600 * 1000)) + 1
  return Math.min(Math.max(diff, 1), maxWeek.value)
}

async function loadOptions(): Promise<void> {
  const [terms, slotsRaw, roomsRaw] = await Promise.all([
    fetchOptions('term'),
    fetchBaseAll<Record<string, unknown>>('time-slots'),
    fetchBaseAll<Record<string, unknown>>('classrooms')
  ])
  termOptions.value = terms
  timeSlots.value = slotsRaw.map(normalizeTimeSlot)
  classrooms.value = roomsRaw.map(normalizeClassroomOption)
  try {
    currentTerm.value = await fetchCurrentTerm()
    termId.value = currentTerm.value.id
  } catch {
    currentTerm.value = null
    termId.value = termOptions.value[0]?.id ?? ''
  }
  if (termId.value) await loadAll()
}

async function loadAll(): Promise<void> {
  if (!termId.value) return
  schedulesLoading.value = true
  classesLoading.value = true
  selectedSchedule.value = null
  conflicts.value = []
  try {
    const [scheduleList, classPage, options, publish] = await Promise.all([
      fetchSchedules({ termId: termId.value }).catch((): ScheduleRow[] => []),
      fetchTeachingClasses({ termId: termId.value, pageSize: 100, status: 'OPEN' }).catch(() => ({
        records: [] as TeachingClassRow[],
        total: '0',
        pageNum: '1',
        pageSize: '100'
      })),
      fetchTeachingClassOptions(termId.value).catch((): TeachingClassOption[] => []),
      fetchSchedulePublishStatus(termId.value).catch((): SchedulePublishStatus | null => null)
    ])
    schedules.value = scheduleList
    classOptions.value = options
    publishInfo.value = publish
    unplanned.value = classPage.records.filter((item) => !item.scheduleCount)
    await loadWeeks(termId.value)
    if (!weeks.value.length) week.value = guessDefaultWeek()
  } finally {
    schedulesLoading.value = false
    classesLoading.value = false
  }
}

async function loadWeeks(term: string): Promise<void> {
  try {
    const info = await fetchTermWeeks(term)
    weeks.value = info.weeks
  } catch {
    weeks.value = []
  }
}

async function refresh(): Promise<void> {
  if (!termId.value) return
  schedulesLoading.value = true
  try {
    const [scheduleList, classPage, publish] = await Promise.all([
      fetchSchedules({ termId: termId.value }),
      fetchTeachingClasses({ termId: termId.value, pageSize: 100, status: 'OPEN' }),
      fetchSchedulePublishStatus(termId.value).catch(() => null)
    ])
    schedules.value = scheduleList
    unplanned.value = classPage.records.filter((item) => !item.scheduleCount)
    publishInfo.value = publish
  } finally {
    schedulesLoading.value = false
  }
}

function handleTermChange(): void {
  week.value = 1
  selectedSchedule.value = null
  void loadAll()
}

async function selectSchedule(id: string): Promise<void> {
  const target = schedules.value.find((item) => item.id === id)
  if (!target) return
  selectedSchedule.value = target
  conflicts.value = []
  if (!termId.value) return
  conflictLoading.value = true
  try {
    conflicts.value = await detectScheduleConflicts({
      classId: target.classId,
      classroomId: target.classroomId,
      timeSlotId: target.timeSlotId,
      weekStart: target.weekStart,
      weekEnd: target.weekEnd,
      weekPattern: target.weekPattern,
      scheduleType: target.scheduleType,
      excludeScheduleId: target.id
    })
  } catch {
    conflicts.value = []
  } finally {
    conflictLoading.value = false
  }
}

function openNewSchedule(): void {
  editorSchedule.value = null
  defaultSlot.value = null
  defaultClassId.value = ''
  editorVisible.value = true
}

function openScheduleForClass(row: TeachingClassRow): void {
  editorSchedule.value = null
  defaultSlot.value = null
  defaultClassId.value = row.id
  editorVisible.value = true
}

function handleCellClick(payload: { dayOfWeek: number; section: number; timeSlotId: string }): void {
  if (!payload.timeSlotId) {
    ElMessage.warning('该节次没有对应的作息时间片，请先在基础数据中维护时间片')
    return
  }
  editorSchedule.value = null
  defaultSlot.value = payload
  defaultClassId.value = ''
  editorVisible.value = true
}

function editSelected(): void {
  if (!selectedSchedule.value) return
  editorSchedule.value = selectedSchedule.value
  defaultSlot.value = null
  defaultClassId.value = ''
  editorVisible.value = true
}

async function removeSelected(): Promise<void> {
  if (!selectedSchedule.value) return
  const agreed = await ElMessageBox.confirm(
    `确认删除「${selectedSchedule.value.courseName}」的排课记录？`,
    '删除排课',
    { type: 'warning' }
  )
    .then(() => true)
    .catch(() => false)
  if (!agreed) return
  await deleteSchedule(selectedSchedule.value.id)
  ElMessage.success('排课已删除')
  selectedSchedule.value = null
  await refresh()
}

async function handleEditorSaved(): Promise<void> {
  await refresh()
  if (editorSchedule.value) await selectSchedule(editorSchedule.value.id)
}

async function handleAutoCommitted(): Promise<void> {
  autoVisible.value = false
  await refresh()
}

async function publishAll(): Promise<void> {
  if (!termId.value) return
  const agreed = await ElMessageBox.confirm(
    '发布后学生/教师课表将可见，确认发布当前学期全部排课？',
    '发布排课',
    { type: 'warning' }
  )
    .then(() => true)
    .catch(() => false)
  if (!agreed) return
  publishing.value = true
  try {
    await publishSchedules(termId.value)
    ElMessage.success('排课已发布')
    await refresh()
  } finally {
    publishing.value = false
  }
}

async function unpublishAll(): Promise<void> {
  if (!termId.value) return
  const agreed = await ElMessageBox.confirm(
    '撤回发布后学生/教师课表将不可见（已有选课数据时后端会拒绝），确认继续？',
    '撤回发布',
    { type: 'warning' }
  )
    .then(() => true)
    .catch(() => false)
  if (!agreed) return
  publishing.value = true
  try {
    await unpublishSchedules(termId.value)
    ElMessage.success('已撤回发布')
    await refresh()
  } finally {
    publishing.value = false
  }
}

async function exportCsv(): Promise<void> {
  if (!termId.value) return
  exporting.value = true
  try {
    const blob = await exportSchedules({ termId: termId.value })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `排课表-${currentTerm.value?.termCode || termId.value}.csv`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } finally {
    exporting.value = false
  }
}

onMounted(async () => {
  await loadOptions().catch(() => undefined)
})
</script>

<style scoped>
.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.toolbar-panel {
  padding-bottom: 0;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.toolbar-left,
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.term-select {
  width: 180px;
}

.week-select {
  width: 150px;
}

.publish-meta {
  font-size: 12px;
}

.schedule-layout {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr) 320px;
  gap: 16px;
  align-items: start;
}

.side-panel,
.grid-panel,
.detail-panel {
  min-height: 560px;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
}

.unplanned-search {
  margin-bottom: 10px;
}

.unplanned-list {
  max-height: 560px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.unplanned-item {
  padding: 10px 12px;
  border: 1px solid var(--jwc-border);
  border-radius: 10px;
  background: #fbfcff;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.unplanned-item:hover {
  border-color: var(--jwc-brand);
  box-shadow: 0 6px 16px rgba(47, 107, 255, 0.12);
}

.unplanned-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--jwc-ink);
}

.unplanned-sub {
  margin-top: 4px;
  font-size: 11px;
  color: var(--jwc-muted);
}

.detail-actions {
  display: flex;
  gap: 4px;
}

.conflict-head {
  margin: 16px 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--jwc-ink);
}

.conflict-list {
  margin: 4px 0 0;
  padding-left: 18px;
  font-size: 12px;
  line-height: 1.7;
}

@media (max-width: 1280px) {
  .schedule-layout {
    grid-template-columns: 220px minmax(0, 1fr);
  }

  .detail-panel {
    grid-column: 1 / -1;
    min-height: auto;
  }
}

@media (max-width: 900px) {
  .schedule-layout {
    grid-template-columns: 1fr;
  }
}
</style>