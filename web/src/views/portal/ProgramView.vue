<template>
  <div class="page-container" v-loading="loading">
    <div class="page-heading">
      <div>
        <h2 class="page-title">培养计划</h2>
        <p class="page-subtitle">按学期查看应修课程、学分要求与当前修读状态。</p>
      </div>
    </div>

    <el-empty v-if="!loading && !program" description="未查询到培养方案，请联系教学秘书" />

    <template v-if="program">
      <el-card class="section-card" shadow="never">
        <div class="program-head">
          <div>
            <div class="program-name">{{ program.programName }}</div>
            <div class="muted">
              {{ program.majorName }}
              <span v-if="program.directionName"> · {{ program.directionName }}</span>
              · {{ program.gradeYear }} 级 · 第 {{ program.versionNo }} 版
            </div>
          </div>
          <el-tag effect="plain">总学分 {{ program.totalCredits }}</el-tag>
        </div>

        <div class="summary-grid">
          <div class="summary-item">
            <div class="label">方案课程数</div>
            <div class="value">{{ program.summary.courseCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">方案总学分</div>
            <div class="value primary">{{ program.summary.totalCredits }}</div>
          </div>
          <div class="summary-item">
            <div class="label">已通过课程</div>
            <div class="value success">{{ program.summary.passedCourseCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">已通过学分</div>
            <div class="value success">{{ program.summary.passedCredits }}</div>
          </div>
          <div class="summary-item">
            <div class="label">当前学期</div>
            <div class="value">第 {{ program.currentTermNo }} 学期</div>
          </div>
        </div>
      </el-card>

      <el-card class="section-card" shadow="never">
        <el-tabs v-model="activeTerm">
          <el-tab-pane
            v-for="term in program.terms"
            :key="term.termNo"
            :label="`${term.termName}（${term.requiredCredits} 学分）`"
            :name="term.termNo"
          >
            <el-table :data="term.courses" border stripe size="small">
              <el-table-column prop="courseCode" label="课程号" width="120" />
              <el-table-column prop="courseName" label="课程名称" min-width="180" />
              <el-table-column prop="categoryName" label="课程类别" min-width="160" show-overflow-tooltip />
              <el-table-column prop="credit" label="学分" width="80" align="center" />
              <el-table-column prop="totalHours" label="学时" width="80" align="center" />
              <el-table-column label="考核方式" width="100" align="center">
                <template #default="{ row }">{{ labelOf(ASSESS_TYPE_LABELS, row.assessType) }}</template>
              </el-table-column>
              <el-table-column label="修读属性" width="110" align="center">
                <template #default="{ row }">{{ labelOf(COURSE_ATTR_LABELS, row.courseAttr) }}</template>
              </el-table-column>
              <el-table-column label="修读状态" width="100" align="center">
                <template #default="{ row }">
                  <el-tag :type="statusType(row.studyStatus)" size="small">
                    {{ statusText(row.studyStatus) }}
                  </el-tag>
                </template>
              </el-table-column>
              <template #empty>
                <el-empty description="该学期暂无应修课程" :image-size="60" />
              </template>
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </el-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { fetchProgram } from '@/api/portal'
import type { Program } from '@/api/types'
import { ASSESS_TYPE_LABELS, COURSE_ATTR_LABELS, labelOf } from '@/utils/labels'

const loading = ref(false)
const program = ref<Program | null>(null)
const activeTerm = ref<number | null>(null)

function statusType(status: string) {
  switch (status) {
    case 'PASSED':
      return 'success'
    case 'FAILED':
      return 'danger'
    case 'STUDYING':
      return 'warning'
    default:
      return 'info'
  }
}

function statusText(status: string) {
  switch (status) {
    case 'PASSED':
      return '已通过'
    case 'FAILED':
      return '未通过'
    case 'STUDYING':
      return '在修'
    case 'NOT_STARTED':
      return '未修'
    default:
      return status
  }
}

async function loadProgram() {
  loading.value = true
  try {
    program.value = await fetchProgram()
    if (program.value?.terms.length && activeTerm.value === null) {
      activeTerm.value =
        program.value.terms.find((item) => item.termNo === program.value?.currentTermNo)?.termNo ??
        program.value.terms[0].termNo
    }
  } finally {
    loading.value = false
  }
}

onMounted(loadProgram)
</script>

<style scoped>
.program-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 22px;
  padding: 2px 2px 4px;
}

.program-name {
  margin-bottom: 7px;
  color: var(--jwc-ink);
  font-size: 20px;
  font-weight: 700;
}
</style>