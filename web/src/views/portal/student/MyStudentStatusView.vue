<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h1 class="page-title">我的学籍</h1>
        <p class="page-subtitle">学籍状态、注册记录、专业历史与证书信息</p>
      </div>
    </div>

    <div v-loading="loading">
      <template v-if="info">
        <el-card shadow="never" class="hero-card">
          <div class="hero">
            <div class="avatar">{{ info.student.studentName?.slice(0, 1) }}</div>
            <div class="hero-main">
              <h2>{{ info.student.studentName }} <span>{{ info.student.studentNo }}</span></h2>
              <p>{{ info.student.majorName }} · {{ info.student.className }} · {{ info.student.deptName }}</p>
              <div class="hero-tags">
                <el-tag :type="statusTag(info.student.studyStatus)" effect="dark">{{ statusLabel(info.student.studyStatus) }}</el-tag>
                <el-tag type="info" effect="plain">入学 {{ info.student.enrollmentDate || '-' }}</el-tag>
                <el-tag type="info" effect="plain">最长年限至 {{ info.student.maxStudyEndDate || '-' }}</el-tag>
              </div>
            </div>
          </div>
        </el-card>

        <div class="grid">
          <el-card shadow="never">
            <template #header><b>注册记录</b></template>
            <el-table :data="info.registrations" size="small" stripe>
              <el-table-column prop="termCode" label="学期" width="130" />
              <el-table-column prop="registerType" label="类型" width="100" />
              <el-table-column prop="registerStatus" label="状态" width="110" />
              <el-table-column prop="registerTime" label="时间" min-width="160" />
            </el-table>
          </el-card>

          <el-card shadow="never">
            <template #header><b>学籍异动</b></template>
            <el-table :data="info.statusChanges" size="small" stripe>
              <el-table-column prop="changeType" label="类型" width="100" />
              <el-table-column prop="status" label="状态" width="110" />
              <el-table-column prop="effectiveDate" label="生效日期" width="110" />
              <el-table-column prop="reason" label="原因" min-width="150" show-overflow-tooltip />
            </el-table>
          </el-card>

          <el-card shadow="never">
            <template #header><b>专业历史</b></template>
            <el-table :data="info.majorHistories" size="small" stripe>
              <el-table-column prop="majorName" label="专业" min-width="130" />
              <el-table-column prop="className" label="班级" min-width="140" />
              <el-table-column prop="changeType" label="类型" width="100" />
            </el-table>
          </el-card>

          <el-card shadow="never">
            <template #header><b>证书</b></template>
            <el-table :data="info.certificates" size="small" stripe>
              <el-table-column prop="certificateNo" label="证书编号" min-width="190" />
              <el-table-column prop="certificateType" label="类型" width="110" />
              <el-table-column prop="issueDate" label="发放日期" width="110" />
            </el-table>
          </el-card>
        </div>

        <el-card v-if="info.disciplines?.length" shadow="never" class="discipline-card">
          <template #header><b>处分记录</b></template>
          <el-table :data="info.disciplines" size="small" stripe>
            <el-table-column prop="disciplineType" label="处分类型" width="120" />
            <el-table-column prop="reason" label="原因" min-width="200" />
            <el-table-column prop="decisionNo" label="决定书号" width="150" />
            <el-table-column prop="status" label="状态" width="100" />
          </el-table>
        </el-card>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getMyStudentInfo, type StudentDetail } from '@/api/student'

const loading = ref(false)
const info = ref<StudentDetail | null>(null)

function statusLabel(value?: string) {
  const labels: Record<string, string> = {
    ENROLLED: '在籍',
    SUSPENDED: '休学',
    RETAINED: '保留学籍',
    WITHDRAWN: '退学',
    GRADUATED: '已毕业',
    COMPLETED: '结业'
  }
  return labels[value ?? ''] ?? value ?? '-'
}

function statusTag(value?: string) {
  if (value === 'ENROLLED') return 'success'
  if (value === 'SUSPENDED' || value === 'RETAINED') return 'warning'
  if (value === 'WITHDRAWN') return 'danger'
  return 'info'
}

onMounted(async () => {
  loading.value = true
  try {
    info.value = await getMyStudentInfo()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 16px; }
.hero-card { border: 0; background: linear-gradient(135deg, #eef4ff 0%, #f7fbff 60%, #ffffff 100%); }
.hero { display: flex; gap: 20px; align-items: center; }
.avatar { width: 72px; height: 72px; border-radius: 22px; display: grid; place-items: center; background: linear-gradient(135deg, #2f6bff, #14b8d4); color: #fff; font-size: 28px; font-weight: 700; }
.hero h2 { margin: 0 0 6px; font-size: 24px; color: #14213d; }
.hero h2 span { margin-left: 8px; font-size: 14px; color: #8a97b1; font-weight: 500; }
.hero p { margin: 0 0 10px; color: #64748b; }
.hero-tags { display: flex; gap: 8px; flex-wrap: wrap; }
.grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; margin-top: 16px; }
.discipline-card { margin-top: 16px; }
@media (max-width: 900px) { .grid { grid-template-columns: 1fr; } }
</style>