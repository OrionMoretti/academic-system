<template>
  <el-dialog
    :model-value="modelValue"
    :title="isEdit ? '编辑排课' : '新增排课'"
    width="660px"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
    @open="resetForm"
  >
    <el-form :model="form" label-width="110px" class="schedule-form">
      <el-form-item label="教学班" required>
        <el-select v-model="form.classId" filterable placeholder="选择教学班" class="full">
          <el-option
            v-for="item in mergedClassOptions"
            :key="item.id"
            :label="`${item.code || item.name}${item.courseName ? ` · ${item.courseName}` : ''}`"
            :value="item.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="时间片" required>
        <el-select v-model="form.timeSlotId" filterable placeholder="选择上课时间" class="full">
          <el-option
            v-for="slot in sortedTimeSlots"
            :key="slot.id"
            :label="timeSlotLabel(slot)"
            :value="slot.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="教室" required>
        <el-select v-model="form.classroomId" filterable placeholder="选择教室" class="full">
          <el-option
            v-for="room in classrooms"
            :key="room.id"
            :label="room.buildingName ? `${room.buildingName} · ${room.name}` : room.name"
            :value="room.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="周次范围">
        <div class="week-range">
          <el-select v-model="form.weekStart" class="week-select">
            <el-option v-for="week in weekOptions" :key="week" :label="`第${week}周`" :value="week" />
          </el-select>
          <span class="muted">至</span>
          <el-select v-model="form.weekEnd" class="week-select">
            <el-option v-for="week in weekOptions" :key="week" :label="`第${week}周`" :value="week" />
          </el-select>
          <el-select v-model="form.weekPattern" class="week-select">
            <el-option v-for="item in WEEK_PATTERN_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </div>
        <el-input
          v-if="form.weekPattern === 'CUSTOM'"
          v-model="customWeeks"
          class="custom-weeks"
          placeholder="自定义周次，如 1-8,10-16"
        />
      </el-form-item>

      <el-form-item label="课程类型">
        <el-select v-model="form.scheduleType" class="full">
          <el-option v-for="item in SCHEDULE_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>

      <el-form-item label="备注">
        <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit class="full" />
      </el-form-item>

      <el-alert
        v-if="conflicts.length > 0"
        type="error"
        :closable="false"
        show-icon
        title="检测到排课冲突，请先调整后再保存"
        class="conflict-alert"
      >
        <ul class="conflict-list">
          <li v-for="(conflict, index) in conflicts" :key="index">
            【{{ conflictType(conflict.type).label }}】{{ conflict.message || conflict.resourceName }}
          </li>
        </ul>
      </el-alert>
    </el-form>

    <template #footer>
      <div class="dialog-footer">
        <el-button :loading="checking" @click="checkConflicts">检测冲突</el-button>
        <el-button @click="emit('update:modelValue', false)">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  createSchedule,
  detectScheduleConflicts,
  updateSchedule,
  type ClassroomOption,
  type ScheduleRow,
  type TeachingClassOption,
  type TeachingTimeSlot
} from '@/api/teaching'
import {
  WEEKDAY_LABELS,
  WEEK_PATTERN_OPTIONS,
  SCHEDULE_TYPE_OPTIONS,
  conflictType
} from '@/utils/teachingLabels'

const props = withDefaults(
  defineProps<{
    modelValue: boolean
    termId: string
    schedule?: ScheduleRow | null
    defaultSlot?: { dayOfWeek: number; section: number; timeSlotId: string } | null
    defaultClassId?: string
    classOptions?: TeachingClassOption[]
    timeSlots?: TeachingTimeSlot[]
    classrooms?: ClassroomOption[]
    maxWeek?: number
  }>(),
  {
    schedule: null,
    defaultSlot: null,
    defaultClassId: '',
    classOptions: () => [],
    timeSlots: () => [],
    classrooms: () => [],
    maxWeek: 20
  }
)

const emit = defineEmits<{
  (event: 'update:modelValue', value: boolean): void
  (event: 'saved'): void
}>()

const isEdit = computed(() => Boolean(props.schedule?.id))
const conflictEnabled = computed(() => Boolean(props.termId))

interface ScheduleForm {
  classId: string
  classroomId: string
  timeSlotId: string
  weekStart: number
  weekEnd: number
  weekPattern: string
  scheduleType: string
  remark: string
}

const form = reactive<ScheduleForm>({
  classId: '',
  classroomId: '',
  timeSlotId: '',
  weekStart: 1,
  weekEnd: props.maxWeek,
  weekPattern: 'ALL',
  scheduleType: 'THEORY',
  remark: ''
})

const customWeeks = ref('')
const conflicts = ref<{ type: string; resourceName: string; message: string }[]>([])
const checking = ref(false)
const saving = ref(false)

const weekOptions = computed(() => {
  const weeks: number[] = []
  for (let week = 1; week <= Math.max(props.maxWeek, 1); week += 1) weeks.push(week)
  return weeks
})

const sortedTimeSlots = computed(() =>
  [...props.timeSlots].sort((a, b) =>
    a.dayOfWeek === b.dayOfWeek ? a.sectionStart - b.sectionStart : a.dayOfWeek - b.dayOfWeek
  )
)

const mergedClassOptions = computed(() => {
  const options = [...props.classOptions]
  const current = props.schedule
  if (current?.classId && !options.some((item) => item.id === current.classId)) {
    options.unshift({
      id: current.classId,
      name: current.className,
      code: current.classCode,
      courseName: current.courseName,
      termId: current.termId
    })
  }
  return options
})

function timeSlotLabel(slot: TeachingTimeSlot): string {
  const day = WEEKDAY_LABELS[(slot.dayOfWeek || 1) - 1] ?? `星期${slot.dayOfWeek}`
  const time = slot.startTime ? ` ${slot.startTime}-${slot.endTime}` : ''
  return `${day} 第${slot.sectionStart}-${slot.sectionEnd}节${time}`
}

function resetForm(): void {
  conflicts.value = []
  customWeeks.value = ''
  const schedule = props.schedule
  if (schedule?.id) {
    form.classId = schedule.classId
    form.classroomId = schedule.classroomId
    form.timeSlotId = schedule.timeSlotId
    form.weekStart = schedule.weekStart || 1
    form.weekEnd = schedule.weekEnd || props.maxWeek
    form.weekPattern = schedule.weekPattern || 'ALL'
    form.scheduleType = schedule.scheduleType || 'THEORY'
    form.remark = schedule.remark
    if (form.weekPattern !== 'ALL' && form.weekPattern !== 'ODD' && form.weekPattern !== 'EVEN') {
      customWeeks.value = form.weekPattern
      form.weekPattern = 'CUSTOM'
    }
    return
  }
  form.classId = props.defaultClassId || ''
  form.classroomId = ''
  form.timeSlotId = props.defaultSlot?.timeSlotId || ''
  form.weekStart = 1
  form.weekEnd = props.maxWeek
  form.weekPattern = 'ALL'
  form.scheduleType = 'THEORY'
  form.remark = ''
}

function effectivePattern(): string {
  if (form.weekPattern === 'CUSTOM') return customWeeks.value.trim() || 'ALL'
  return form.weekPattern
}

function buildPayload() {
  return {
    classId: form.classId,
    classroomId: form.classroomId,
    timeSlotId: form.timeSlotId,
    weekStart: form.weekStart,
    weekEnd: form.weekEnd,
    weekPattern: effectivePattern(),
    scheduleType: form.scheduleType,
    remark: form.remark
  }
}

function validate(): boolean {
  if (!form.classId || !form.classroomId || !form.timeSlotId) {
    ElMessage.warning('请选择教学班、时间片和教室')
    return false
  }
  if (form.weekStart > form.weekEnd) {
    ElMessage.warning('起始周不能大于结束周')
    return false
  }
  if (form.weekPattern === 'CUSTOM' && !customWeeks.value.trim()) {
    ElMessage.warning('请填写自定义周次，如 1-8,10-16')
    return false
  }
  return true
}

async function checkConflicts(): Promise<boolean> {
  if (!conflictEnabled.value || !validate()) return false
  checking.value = true
  try {
    conflicts.value = await detectScheduleConflicts({
      ...buildPayload(),
      excludeScheduleId: props.schedule?.id
    })
    if (conflicts.value.length === 0) ElMessage.success('未检测到冲突')
    return conflicts.value.length === 0
  } catch {
    return false
  } finally {
    checking.value = false
  }
}

async function save(): Promise<void> {
  if (!validate()) return
  saving.value = true
  try {
    const noConflict = await checkConflicts()
    if (!noConflict) {
      ElMessage.warning('存在排课冲突，请调整后再保存')
      return
    }
    if (props.schedule?.id) {
      await updateSchedule(props.schedule.id, buildPayload())
      ElMessage.success('排课已更新')
    } else {
      await createSchedule(buildPayload())
      ElMessage.success('排课已新增')
    }
    emit('saved')
    emit('update:modelValue', false)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.full {
  width: 100%;
}

.week-range {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.week-select {
  width: 110px;
}

.custom-weeks {
  margin-top: 8px;
}

.conflict-alert {
  margin-bottom: 8px;
}

.conflict-list {
  margin: 4px 0 0;
  padding-left: 18px;
  font-size: 12px;
  line-height: 1.7;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>