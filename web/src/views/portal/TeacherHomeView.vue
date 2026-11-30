<template>
  <div class="page-container" v-loading="loading">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的课程</h2>
        <p class="page-subtitle">当前学期教学班、选课人数与课表安排。</p>
      </div>
    </div>

    <el-empty v-if="!loading && !home" description="未查询到教师档案或当前学期任课信息" />

    <template v-if="home">
      <el-card class="section-card" shadow="never">
        <div class="teacher-head">
          <el-avatar :size="60" class="teacher-avatar">{{ home.teacher.teacherName.slice(0, 1) }}</el-avatar>
          <div class="teacher-info">
            <div class="teacher-name">
              {{ home.teacher.teacherName }}
              <el-tag size="small" effect="plain">{{ home.teacher.title || '教师' }}</el-tag>
            </div>
            <div class="muted">
              {{ home.teacher.teacherNo }} · {{ home.teacher.deptName }}
              <span v-if="home.teacher.degree"> · {{ home.teacher.degree }}</span>
            </div>
            <div class="muted">
              当前学期：{{ home.currentTermName }}
              <span v-if="home.teacher.phone"> · {{ home.teacher.phone }}</span>
              <span v-if="home.teacher.email"> · {{ home.teacher.email }}</span>
            </div>
          </div>
        </div>

        <div class="summary-grid">
          <div class="summary-item">
            <div class="label">当前学期教学班</div>
            <div class="value primary">{{ home.totalClasses }}</div>
          </div>
          <div class="summary-item">
            <div class="label">选课学生数</div>
            <div class="value">{{ home.totalStudents }}</div>
          </div>
          <div class="summary-item">
            <div class="label">总学时</div>
            <div class="value">{{ home.totalHours }}</div>
          </div>
        </div>
      </el-card>

      <el-card class="section-card" shadow="never">
        <template #header>
          <span>教学班与课表</span>
        </template>
        <el-table :data="home.teachingClasses" border stripe size="small">
          <el-table-column type="expand">
            <template #default="{ row }">
              <div class="schedule-panel">
                <el-table v-if="row.schedules.length" :data="row.schedules" size="small" border>
                  <el-table-column label="星期" width="90">
                    <template #default="{ row: schedule }">{{ dayText(schedule.dayOfWeek) }}</template>
                  </el-table-column>
                  <el-table-column label="节次" width="110">
                    <template #default="{ row: schedule }">
                      第 {{ schedule.sectionStart }}-{{ schedule.sectionEnd }} 节
                    </template>
                  </el-table-column>
                  <el-table-column label="周次" width="140">
                    <template #default="{ row: schedule }">
                      {{ schedule.weekStart }}-{{ schedule.weekEnd }} 周
                      <span v-if="schedule.weekPattern !== 'ALL'">（{{ weekPatternText(schedule.weekPattern) }}）</span>
                    </template>
                  </el-table-column>
                  <el-table-column label="教室">
                    <template #default="{ row: schedule }">
                      {{ schedule.buildingName || '' }}{{ schedule.classroomName || '' }}
                    </template>
                  </el-table-column>
                </el-table>
                <el-empty v-else description="该教学班尚未排课" :image-size="50" />
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="classCode" label="教学班号" width="120" />
          <el-table-column prop="className" label="教学班名称" min-width="170" show-overflow-tooltip />
          <el-table-column prop="courseCode" label="课程号" width="110" />
          <el-table-column prop="courseName" label="课程名称" min-width="160" show-overflow-tooltip />
          <el-table-column label="类型" width="80" align="center">
            <template #default="{ row }">{{ labelOf(CLASS_TYPE_LABELS, row.classType) }}</template>
          </el-table-column>
          <el-table-column prop="credit" label="学分" width="70" align="center" />
          <el-table-column prop="totalHours" label="学时" width="70" align="center" />
          <el-table-column label="选课/容量" width="100" align="center">
            <template #default="{ row }">{{ row.selectedCount }} / {{ row.capacity }}</template>
          </el-table-column>
          <el-table-column label="任课角色" width="90" align="center">
            <template #default="{ row }">{{ labelOf(TEACHER_ROLE_LABELS, row.teacherRole) }}</template>
          </el-table-column>
          <template #empty>
            <el-empty description="当前学期暂无教学班" :image-size="60" />
          </template>
        </el-table>
      </el-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { fetchTeacherHome } from '@/api/portal'
import type { TeacherHome } from '@/api/types'
import { CLASS_TYPE_LABELS, labelOf, TEACHER_ROLE_LABELS } from '@/utils/labels'

const loading = ref(false)
const home = ref<TeacherHome | null>(null)

function dayText(day: number) {
  return ['', '周一', '周二', '周三', '周四', '周五', '周六', '周日'][day] || `周${day}`
}

function weekPatternText(pattern: string) {
  if (pattern === 'ODD') return '单周'
  if (pattern === 'EVEN') return '双周'
  return pattern
}

async function loadData() {
  loading.value = true
  try {
    home.value = await fetchTeacherHome()
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.teacher-head {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-bottom: 24px;
  padding: 22px;
  border: 1px solid rgba(47, 107, 255, 0.1);
  border-radius: 16px;
  background:
    radial-gradient(circle at 92% 0%, rgba(20, 184, 212, 0.12), transparent 38%),
    linear-gradient(135deg, rgba(47, 107, 255, 0.1), rgba(255, 255, 255, 0.7));
}

.teacher-avatar {
  flex: 0 0 auto;
  border: 3px solid #fff;
  background: linear-gradient(135deg, #0f9f6e, var(--jwc-cyan));
  color: #fff;
  font-size: 24px;
  box-shadow: 0 12px 26px rgba(15, 159, 110, 0.18);
}

.teacher-info {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.teacher-name {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--jwc-ink);
  font-size: 21px;
  font-weight: 700;
}

.schedule-panel {
  padding: 14px 24px;
  background: #f7f9ff;
}
</style>