<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的成绩</h2>
        <p class="page-subtitle">查询各学期课程成绩、绩点与学分，并下载官方成绩单 PDF。</p>
      </div>
      <el-button type="primary" :icon="Download" :loading="downloading" @click="handleDownloadTranscript">
        下载成绩单 PDF
      </el-button>
    </div>

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">累计平均绩点</div>
        <div class="value primary">{{ formatScore(gpa?.cumulativeGpa) }}</div>
      </div>
      <div class="summary-item">
        <div class="label">本学期平均绩点</div>
        <div class="value">{{ formatScore(gpa?.termGpa) }}</div>
      </div>
      <div class="summary-item">
        <div class="label">学年平均绩点</div>
        <div class="value">{{ formatScore(gpa?.yearGpa) }}</div>
      </div>
      <div class="summary-item">
        <div class="label">已获总学分</div>
        <div class="value">{{ formatScore(transcript?.totalCredits ?? earnedCredits) }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="termId" placeholder="全部学期" class="term-filter" clearable>
          <el-option v-for="term in terms" :key="term.id" :label="term.label" :value="term.id" />
        </el-select>
        <div class="filters-right">
          <span class="muted">共 {{ filteredGrades.length }} 门课程</span>
          <el-button :icon="DataAnalysis" @click="gpaDialogVisible = true">绩点明细</el-button>
          <el-button :icon="Refresh" @click="loadAll">刷新</el-button>
        </div>
      </div>
    </el-card>

    <el-card class="panel" shadow="never">
      <el-table v-loading="loading" :data="filteredGrades" stripe class="data-table" empty-text="暂无成绩记录">
        <el-table-column label="学期" prop="termName" width="130" />
        <el-table-column label="课程" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="cell-title">{{ row.courseName }}</div>
            <div class="cell-sub">{{ row.courseCode }} · {{ row.classCode || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="课程性质" width="100" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.courseType" size="small" effect="plain" type="info">{{ row.courseType }}</el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="学分" width="80" align="right">
          <template #default="{ row }">{{ formatScore(row.credit) }}</template>
        </el-table-column>
        <el-table-column label="总评" width="90" align="right">
          <template #default="{ row }">
            <span class="score-text">{{ displayScore(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="等级" width="100" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.levelResult" size="small" effect="plain">{{ levelLabel(row.levelResult) }}</el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="绩点" width="80" align="right">
          <template #default="{ row }">{{ formatScore(row.gradePoint) }}</template>
        </el-table-column>
        <el-table-column label="是否通过" width="92" align="center">
          <template #default="{ row }">
            <el-tag :type="Number(row.isPass) === 1 ? 'success' : 'danger'" size="small" effect="light">
              {{ Number(row.isPass) === 1 ? '通过' : '未通过' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="成绩性质" width="100" align="center">
          <template #default="{ row }">
            <span class="muted">{{ recordTypeLabel(row.recordType) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="考试状态" width="96" align="center">
          <template #default="{ row }">
            <span class="muted">{{ examStatusLabel(row.examStatus) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="muted">{{ row.archiveRemark || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="goDetail(row)">成绩明细</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card v-if="transcript" v-loading="transcriptLoading" class="panel" shadow="never">
      <div class="panel-header">
        <div class="panel-title">成绩单预览</div>
        <span class="muted">下载的 PDF 成绩单由教务系统生成，以签章版本为准</span>
      </div>
      <el-descriptions :column="3" border class="student-desc">
        <el-descriptions-item label="姓名">{{ transcript.student.studentName }}</el-descriptions-item>
        <el-descriptions-item label="学号">{{ transcript.student.studentNo }}</el-descriptions-item>
        <el-descriptions-item label="专业">{{ transcript.student.majorName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="班级">{{ transcript.student.className || '—' }}</el-descriptions-item>
        <el-descriptions-item label="院系">{{ transcript.student.deptName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="累计绩点">{{ formatScore(transcript.cumulativeGpa) }}</el-descriptions-item>
      </el-descriptions>
      <el-collapse v-if="transcript.terms.length" class="transcript-terms">
        <el-collapse-item v-for="term in transcript.terms" :key="term.termId" :name="term.termId">
          <template #title>
            <span class="term-title">{{ term.termName }}</span>
            <span class="muted term-count">{{ term.courses.length }} 门课程</span>
          </template>
          <el-table :data="term.courses" size="small" border>
            <el-table-column label="课程代码" prop="courseCode" width="120" />
            <el-table-column label="课程名称" prop="courseName" min-width="180" />
            <el-table-column label="学分" width="80" align="right">
              <template #default="{ row }">{{ formatScore(row.credit) }}</template>
            </el-table-column>
            <el-table-column label="总评" width="80" align="right">
              <template #default="{ row }">{{ displayScore(row) }}</template>
            </el-table-column>
            <el-table-column label="等级" width="90" align="center">
              <template #default="{ row }">{{ row.levelResult ? levelLabel(row.levelResult) : '—' }}</template>
            </el-table-column>
            <el-table-column label="绩点" width="80" align="right">
              <template #default="{ row }">{{ formatScore(row.gradePoint) }}</template>
            </el-table-column>
          </el-table>
        </el-collapse-item>
      </el-collapse>
      <el-empty v-else description="暂无成绩单数据" :image-size="80" />
    </el-card>

    <el-dialog v-model="gpaDialogVisible" title="绩点明细" width="720px" destroy-on-close>
      <el-table :data="gpa?.details ?? []" border size="small" empty-text="暂无绩点统计">
        <el-table-column label="统计类型" width="110">
          <template #default="{ row }">{{ statTypeLabel(row.statType) }}</template>
        </el-table-column>
        <el-table-column label="学期" width="130">
          <template #default="{ row }">{{ row.academicYear || row.termId || '—' }}</template>
        </el-table-column>
        <el-table-column label="绩点" width="90" align="right">
          <template #default="{ row }">{{ formatScore(row.gpa) }}</template>
        </el-table-column>
        <el-table-column label="学分" width="90" align="right">
          <template #default="{ row }">{{ formatScore(row.credits) }}</template>
        </el-table-column>
        <el-table-column label="学分绩点" width="110" align="right">
          <template #default="{ row }">{{ formatScore(row.gradePoints) }}</template>
        </el-table-column>
        <el-table-column label="计算时间" min-width="160">
          <template #default="{ row }">{{ formatDateTimeText(row.calcTime) }}</template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { DataAnalysis, Download, Refresh } from '@element-plus/icons-vue'
import {
  downloadTranscriptPdf,
  fetchMyGpa,
  fetchMyGrades,
  fetchMyTranscript,
  type MyGpa,
  type MyGradeRow,
  type Transcript
} from '@/api/grades'
import {
  examStatusLabel,
  formatDateTimeText,
  formatScore,
  levelLabel,
  recordTypeLabel
} from '@/utils/gradeLabels'
import { exportFilename, saveBlob } from '@/utils/download'

const router = useRouter()
const terms = ref<{ id: string; label: string }[]>([])
const termId = ref('')
const grades = ref<MyGradeRow[]>([])
const gpa = ref<MyGpa | null>(null)
const transcript = ref<Transcript | null>(null)
const loading = ref(false)
const transcriptLoading = ref(false)
const downloading = ref(false)
const gpaDialogVisible = ref(false)

const filteredGrades = computed(() => {
  if (!termId.value) return grades.value
  return grades.value.filter((item) => item.termId === termId.value)
})

const earnedCredits = computed(() =>
  filteredGrades.value
    .filter((item) => Number(item.isPass) === 1)
    .reduce((sum, item) => sum + (Number(item.credit) || 0), 0)
)

function displayScore(row: MyGradeRow): string {
  const value = row.archiveScore ?? row.totalScore
  return formatScore(value)
}

function statTypeLabel(statType: string | null | undefined): string {
  const labels: Record<string, string> = {
    TERM: '学期绩点',
    YEAR: '学年绩点',
    CUMULATIVE: '累计绩点'
  }
  return statType ? labels[statType] || statType : '—'
}

async function initialize(): Promise<void> {
  await loadAll()
}

async function loadAll(): Promise<void> {
  await Promise.all([loadGrades(), loadGpa(), loadTranscript()])
}

async function loadGrades(): Promise<void> {
  loading.value = true
  try {
    grades.value = await fetchMyGrades()
    const seen = new Set<string>()
    const options: { id: string; label: string }[] = []
    for (const item of grades.value) {
      if (!item.termId || seen.has(item.termId)) continue
      seen.add(item.termId)
      options.push({ id: item.termId, label: item.termName || item.termId })
    }
    terms.value = options
  } catch {
    grades.value = []
  } finally {
    loading.value = false
  }
}

async function loadGpa(): Promise<void> {
  try {
    gpa.value = await fetchMyGpa()
  } catch {
    gpa.value = null
  }
}

async function loadTranscript(): Promise<void> {
  transcriptLoading.value = true
  try {
    transcript.value = await fetchMyTranscript()
  } catch {
    transcript.value = null
  } finally {
    transcriptLoading.value = false
  }
}

async function handleDownloadTranscript(): Promise<void> {
  downloading.value = true
  try {
    const blob = await downloadTranscriptPdf()
    const studentNo = transcript.value?.student.studentNo || ''
    const studentName = transcript.value?.student.studentName || ''
    saveBlob(blob, exportFilename(`成绩单_${studentNo}${studentName ? `_${studentName}` : ''}`, 'pdf'))
    ElMessage.success('成绩单已开始下载')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '成绩单下载失败')
  } finally {
    downloading.value = false
  }
}

function goDetail(row: MyGradeRow): void {
  void router.push({
    path: '/portal/grades/detail',
    query: { courseCode: row.courseCode, termId: row.termId }
  })
}

onMounted(initialize)
</script>

<style scoped>
.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.filters {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.filters-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.term-filter {
  width: 200px;
}

.cell-title {
  color: var(--jwc-ink);
  font-weight: 600;
}

.cell-sub {
  color: var(--jwc-muted);
  font-size: 12px;
  margin-top: 3px;
}

.score-text {
  color: var(--jwc-ink);
  font-weight: 600;
}

.panel-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.panel-title {
  color: var(--jwc-ink);
  font-size: 15px;
  font-weight: 600;
}

.student-desc {
  margin-bottom: 16px;
}

.transcript-terms {
  border: none;
}

.term-title {
  color: var(--jwc-ink);
  font-weight: 600;
}

.term-count {
  margin-left: 12px;
  font-size: 12px;
}
</style>