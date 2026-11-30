<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的教学班</h2>
        <p class="page-subtitle">
          {{ home?.currentTermName ? `当前学期：${home.currentTermName}` : '查看当前学期本人承担的教学班与课表' }}
        </p>
      </div>
      <div class="heading-actions">
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <div v-if="stats.length > 0" class="stat-row">
      <div v-for="item in stats" :key="item.label" class="stat-card">
        <div class="stat-label">{{ item.label }}</div>
        <div class="stat-value">{{ item.value }}</div>
      </div>
    </div>

    <el-alert v-if="errorMessage" type="error" :closable="false" show-icon :title="errorMessage" class="error-alert">
      <el-button link type="primary" @click="load">重新加载</el-button>
    </el-alert>

    <div v-loading="loading" class="class-grid">
      <el-card v-for="item in classes" :key="item.classId" class="class-card" shadow="never">
        <div class="class-head">
          <div>
            <div class="class-name">{{ item.className || item.classCode }}</div>
            <div class="class-sub">{{ item.courseName }} · {{ item.classCode }}</div>
          </div>
          <el-tag :type="classType(item.classType).type" effect="light" size="small">
            {{ classType(item.classType).label }}
          </el-tag>
        </div>

        <div class="class-meta">
          <span>学分 {{ item.credit || '-' }}</span>
          <span>学时 {{ item.totalHours ?? '-' }}</span>
          <span>学生 {{ item.selectedCount ?? 0 }}/{{ item.capacity ?? '-' }}</span>
          <span>{{ teacherRole(item.teacherRole).label }}</span>
        </div>

        <div class="schedule-block">
          <div class="schedule-title">课表</div>
          <template v-if="item.schedules && item.schedules.length > 0">
            <div v-for="(schedule, index) in item.schedules" :key="index" class="schedule-line">
              {{ scheduleText(schedule) }}
            </div>
          </template>
          <div v-else class="muted">暂无排课记录</div>
        </div>

        <div class="class-actions">
          <el-button type="primary" plain size="small" @click="gotoApplies(item, 'adjust')">调课申请</el-button>
          <el-button plain size="small" @click="gotoApplies(item, 'borrow')">教室借用</el-button>
        </div>
      </el-card>

      <el-empty
        v-if="!loading && classes.length === 0"
        description="当前学期暂无教学班"
        :image-size="90"
        class="empty-block"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchTeacherHome } from '@/api/portal'
import type { ScheduleItem, TeacherHome, TeachingClass } from '@/api/types'
import { classType, teacherRole, weekText, WEEKDAY_LABELS } from '@/utils/teachingLabels'

const router = useRouter()
const loading = ref(false)
const errorMessage = ref('')
const home = ref<TeacherHome | null>(null)

const classes = computed<TeachingClass[]>(() => home.value?.teachingClasses ?? [])

const stats = computed(() => {
  if (!home.value) return []
  return [
    { label: '教学班', value: String(home.value.totalClasses ?? classes.value.length) },
    { label: '学生人数', value: String(home.value.totalStudents ?? 0) },
    { label: '总学时', value: String(home.value.totalHours ?? 0) }
  ]
})

function scheduleText(schedule: ScheduleItem): string {
  const day = WEEKDAY_LABELS[(schedule.dayOfWeek || 1) - 1] ?? ''
  const week = weekText(schedule.weekStart, schedule.weekEnd, schedule.weekPattern)
  const room = schedule.classroomName || schedule.buildingName || ''
  return `${day} 第${schedule.sectionStart}-${schedule.sectionEnd}节 ${week}${room ? ` · ${room}` : ''}`
}

function gotoApplies(item: TeachingClass, tab: 'adjust' | 'borrow'): void {
  void router.push({
    path: '/portal/teacher/applies',
    query: { tab, classId: String(item.classId) }
  })
}

async function load(): Promise<void> {
  loading.value = true
  errorMessage.value = ''
  try {
    home.value = await fetchTeacherHome()
  } catch {
    errorMessage.value = '教学班数据加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void load()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  gap: 10px;
}

.stat-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 220px));
  gap: 14px;
  margin-top: 18px;
}

.stat-card {
  padding: 16px 20px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
  background: linear-gradient(135deg, #ffffff, #f3f7ff);
}

.stat-label {
  font-size: 12px;
  color: var(--jwc-muted);
}

.stat-value {
  margin-top: 6px;
  font-size: 26px;
  font-weight: 700;
  color: var(--jwc-brand);
}

.error-alert {
  margin-top: 16px;
}

.class-grid {
  margin-top: 18px;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 16px;
  min-height: 200px;
}

.class-card {
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}

.class-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 26px rgba(31, 64, 139, 0.12);
}

.class-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.class-name {
  font-size: 15px;
  font-weight: 700;
  color: var(--jwc-ink);
}

.class-sub {
  margin-top: 4px;
  font-size: 12px;
  color: var(--jwc-muted);
}

.class-meta {
  margin-top: 12px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px 18px;
  font-size: 12px;
  color: var(--jwc-text);
}

.schedule-block {
  margin-top: 14px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f7faff;
  border: 1px dashed var(--jwc-border);
}

.schedule-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--jwc-ink);
  margin-bottom: 6px;
}

.schedule-line {
  font-size: 12px;
  line-height: 1.7;
  color: var(--jwc-text);
}

.class-actions {
  margin-top: 16px;
  display: flex;
  gap: 8px;
  justify-content: flex-end;
}

.empty-block {
  grid-column: 1 / -1;
}

@media (max-width: 900px) {
  .stat-row {
    grid-template-columns: 1fr;
  }
}
</style>