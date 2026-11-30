<template>
  <div class="auto-panel">
    <el-form label-width="96px" class="auto-form">
      <el-form-item label="教学班">
        <div class="class-picker">
          <el-select
            v-model="selectedClassIds"
            multiple
            filterable
            collapse-tags
            collapse-tags-tooltip
            placeholder="选择需要自动排课的教学班"
            class="full"
          >
            <el-option
              v-for="item in classOptions"
              :key="item.id"
              :label="`${item.code || item.name}${item.courseName ? ` · ${item.courseName}` : ''}`"
              :value="item.id"
            />
          </el-select>
          <el-button link type="primary" @click="selectAll">全选</el-button>
          <el-button link @click="selectedClassIds = []">清空</el-button>
        </div>
      </el-form-item>

      <el-form-item label="每周节次">
        <el-select v-model="weeklySessions" class="mini">
          <el-option :value="2" label="2 节" />
          <el-option :value="4" label="4 节" />
          <el-option :value="6" label="6 节" />
        </el-select>
        <el-checkbox v-model="allowEvening" class="option-gap">允许晚间</el-checkbox>
        <el-checkbox v-model="avoidFriday">尽量避开周五</el-checkbox>
      </el-form-item>

      <el-form-item label="最大耗时">
        <el-select v-model="maxSeconds" class="mini">
          <el-option :value="10" label="10 秒" />
          <el-option :value="20" label="20 秒" />
          <el-option :value="30" label="30 秒" />
          <el-option :value="60" label="60 秒" />
        </el-select>
        <el-button type="primary" class="option-gap" :loading="running" @click="run">
          {{ result ? '重新生成' : '智能生成' }}
        </el-button>
      </el-form-item>
    </el-form>

    <el-alert
      v-if="!termId"
      type="warning"
      :closable="false"
      show-icon
      title="请先在页面顶部选择学期"
      class="tips"
    />

    <template v-if="result">
      <div class="stats">
        <div class="stat-card">
          <span class="stat-label">已安排</span>
          <span class="stat-value">{{ result.assignments.length }}</span>
        </div>
        <div class="stat-card">
          <span class="stat-label">未安排</span>
          <span class="stat-value danger">{{ result.unassigned.length }}</span>
        </div>
        <div class="stat-card">
          <span class="stat-label">搜索节点</span>
          <span class="stat-value">{{ result.stats.nodes }}</span>
        </div>
        <div class="stat-card">
          <span class="stat-label">耗时</span>
          <span class="stat-value">{{ result.stats.elapsedMs }} ms</span>
        </div>
        <div class="stat-card">
          <span class="stat-label">解评分</span>
          <span class="stat-value">{{ result.stats.score }}</span>
        </div>
      </div>

      <div class="preview-head">
        <span>排课预览（未落库）</span>
        <el-button type="success" :loading="committing" @click="commit">确认落库</el-button>
      </div>

      <el-table :data="result.assignments" size="small" stripe max-height="320">
        <el-table-column label="教学班" min-width="180">
          <template #default="{ row }">
            <div class="cell-title">{{ row.className || classLabel(row.classId) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="教室" min-width="130">
          <template #default="{ row }">{{ row.classroomName || classroomLabel(row.classroomId) }}</template>
        </el-table-column>
        <el-table-column label="时间" min-width="150">
          <template #default="{ row }">{{ slotLabel(row.timeSlotId) }}</template>
        </el-table-column>
        <el-table-column label="周次" min-width="110">
          <template #default="{ row }">{{ weekText(row.weekStart, row.weekEnd, row.weekPattern) }}</template>
        </el-table-column>
        <el-table-column label="类型" width="90">
          <template #default="{ row }">{{ scheduleType(row.scheduleType).label }}</template>
        </el-table-column>
      </el-table>

      <template v-if="result.unassigned.length > 0">
        <div class="unassigned-title">未能安排的班级</div>
        <el-table :data="result.unassigned" size="small">
          <el-table-column label="教学班" min-width="180">
            <template #default="{ row }">{{ row.className || classLabel(row.classId) }}</template>
          </el-table-column>
          <el-table-column label="原因" prop="reason" min-width="220" />
        </el-table>
      </template>
    </template>
    <el-empty v-else-if="!running" description="选择教学班后点击「智能生成」，先预览结果再确认落库" />
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  autoSchedule,
  commitAutoSchedule,
  type AutoScheduleResult,
  type TeachingClassOption,
  type TeachingTimeSlot
} from '@/api/teaching'
import { WEEKDAY_LABELS, scheduleType, weekText } from '@/utils/teachingLabels'

const props = withDefaults(
  defineProps<{
    termId: string
    classOptions?: TeachingClassOption[]
    timeSlots?: TeachingTimeSlot[]
    maxWeek?: number
  }>(),
  {
    classOptions: () => [],
    timeSlots: () => [],
    maxWeek: 20
  }
)

const emit = defineEmits<{
  (event: 'committed'): void
}>()

const selectedClassIds = ref<string[]>([])
const weeklySessions = ref<number>(2)
const allowEvening = ref(false)
const avoidFriday = ref(true)
const maxSeconds = ref(20)
const running = ref(false)
const committing = ref(false)
const result = ref<AutoScheduleResult | null>(null)

const classOptions = computed(() => props.classOptions)

function selectAll(): void {
  selectedClassIds.value = props.classOptions.map((item) => item.id)
}

function classLabel(id: string): string {
  const target = props.classOptions.find((item) => item.id === id)
  return target ? target.name : id
}

function classroomLabel(id: string): string {
  return id ? `教室#${id}` : '-'
}

function slotLabel(timeSlotId: string): string {
  const slot = props.timeSlots.find((item) => item.id === timeSlotId)
  if (!slot) return timeSlotId ? `时间片#${timeSlotId}` : '-'
  const day = WEEKDAY_LABELS[(slot.dayOfWeek || 1) - 1] ?? `星期${slot.dayOfWeek}`
  return `${day} 第${slot.sectionStart}-${slot.sectionEnd}节`
}

async function run(): Promise<void> {
  if (!props.termId) {
    ElMessage.warning('请先选择学期')
    return
  }
  if (selectedClassIds.value.length === 0) {
    ElMessage.warning('请选择需要自动排课的教学班')
    return
  }
  running.value = true
  result.value = null
  try {
    result.value = await autoSchedule({
      termId: props.termId,
      classIds: selectedClassIds.value,
      weeklySessions: weeklySessions.value,
      allowEvening: allowEvening.value,
      avoidFriday: avoidFriday.value,
      maxSeconds: maxSeconds.value
    })
    if (result.value.assignments.length === 0) {
      ElMessage.warning('本次未生成可行排课，请调整节次/班级后重试')
    }
  } finally {
    running.value = false
  }
}

async function commit(): Promise<void> {
  if (!result.value) return
  if (!result.value.requestId) {
    ElMessage.warning('排课预览缺少 requestId，请重新生成后再落库')
    return
  }
  committing.value = true
  try {
    await commitAutoSchedule({
      requestId: result.value.requestId,
      assignments: result.value.assignments
    })
    ElMessage.success('自动排课结果已落库')
    result.value = null
    emit('committed')
  } finally {
    committing.value = false
  }
}

defineExpose({ run })
</script>

<style scoped>
.full {
  width: 100%;
}

.mini {
  width: 110px;
}

.auto-form {
  margin-bottom: 4px;
}

.class-picker {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.class-picker .el-select {
  flex: 1;
}

.option-gap {
  margin-left: 12px;
}

.tips {
  margin: 8px 0 12px;
}

.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(110px, 1fr));
  gap: 10px;
  margin: 10px 0 14px;
}

.stat-card {
  padding: 10px 12px;
  border: 1px solid var(--jwc-border);
  border-radius: 10px;
  background: #fbfcff;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.stat-label {
  font-size: 11px;
  color: var(--jwc-muted);
}

.stat-value {
  font-size: 18px;
  font-weight: 700;
  color: var(--jwc-ink);
}

.stat-value.danger {
  color: #c2410c;
}

.preview-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  font-weight: 600;
  color: var(--jwc-ink);
  margin: 6px 0 10px;
}

.cell-title {
  font-weight: 600;
}

.unassigned-title {
  margin: 14px 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: #c2410c;
}
</style>