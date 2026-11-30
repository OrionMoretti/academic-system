<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">成绩明细</h2>
        <p class="page-subtitle">按课程查看分项成绩、总评构成与历次修读记录。</p>
      </div>
      <el-button :icon="Back" @click="goBack">返回我的成绩</el-button>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="termId" placeholder="全部学期" class="term-filter" clearable @change="handleTermChange">
          <el-option v-for="term in terms" :key="term.id" :label="term.label" :value="term.id" />
        </el-select>
        <el-select
          v-model="courseCode"
          placeholder="选择课程"
          class="course-filter"
          filterable
          @change="handleCourseChange"
        >
          <el-option
            v-for="course in courseOptions"
            :key="course.courseCode"
            :label="`${course.courseName}（${course.courseCode}）`"
            :value="course.courseCode"
          />
        </el-select>
        <div class="filters-right">
          <el-button :icon="Refresh" @click="loadData">刷新</el-button>
        </div>
      </div>
    </el-card>

    <template v-if="selectedRecord">
      <div class="summary-grid">
        <div class="summary-item">
          <div class="label">课程总评</div>
          <div class="value primary">{{ displayScore(selectedRecord) }}</div>
        </div>
        <div class="summary-item">
          <div class="label">课程绩点</div>
          <div class="value">{{ formatScore(selectedRecord.gradePoint) }}</div>
        </div>
        <div class="summary-item">
          <div class="label">等级成绩</div>
          <div class="value">{{ selectedRecord.levelResult ? levelLabel(selectedRecord.levelResult) : '—' }}</div>
        </div>
        <div class="summary-item">
          <div class="label">是否通过</div>
          <div class="value" :class="Number(selectedRecord.isPass) === 1 ? 'success' : 'danger'">
            {{ Number(selectedRecord.isPass) === 1 ? '通过' : '未通过' }}
          </div>
        </div>
        <div class="summary-item">
          <div class="label">学分</div>
          <div class="value">{{ formatScore(selectedRecord.credit) }}</div>
        </div>
      </div>

      <el-card class="panel" shadow="never">
        <div class="panel-header">
          <div class="panel-title">课程与修读信息</div>
          <span class="muted">{{ selectedRecord.termName }} · {{ selectedRecord.classCode || '—' }}</span>
        </div>
        <el-descriptions :column="3" border>
          <el-descriptions-item label="课程名称">{{ selectedRecord.courseName }}</el-descriptions-item>
          <el-descriptions-item label="课程代码">{{ selectedRecord.courseCode }}</el-descriptions-item>
          <el-descriptions-item label="课程性质">{{ selectedRecord.courseType || '—' }}</el-descriptions-item>
          <el-descriptions-item label="计分方式">{{ scoreModeLabel(selectedRecord.scoreMode) }}</el-descriptions-item>
          <el-descriptions-item label="成绩性质">{{ recordTypeLabel(selectedRecord.recordType) }}</el-descriptions-item>
          <el-descriptions-item label="修读次数">第 {{ selectedRecord.attemptNo || 1 }} 次</el-descriptions-item>
          <el-descriptions-item label="考试状态">{{ examStatusLabel(selectedRecord.examStatus) }}</el-descriptions-item>
          <el-descriptions-item label="归档总评">{{ formatScore(selectedRecord.archiveScore) }}</el-descriptions-item>
          <el-descriptions-item label="成绩备注">{{ selectedRecord.archiveRemark || '—' }}</el-descriptions-item>
        </el-descriptions>
      </el-card>

      <el-card class="panel" shadow="never">
        <div class="panel-header">
          <div class="panel-title">分项成绩</div>
          <span class="muted">分项成绩仅支持查询当前学期已录入数据</span>
        </div>
        <el-alert
          v-if="detailComponents.length === 0"
          type="info"
          show-icon
          :closable="false"
          title="暂无可查询的分项成绩"
          description="往期课程或任课教师尚未录入分项成绩时不展示分项明细，课程总评以上表为准。"
        />
        <el-table v-else :data="detailComponents" stripe border>
          <el-table-column label="分项类型" width="140">
            <template #default="{ row }">{{ componentTypeLabel(row.componentType) }}</template>
          </el-table-column>
          <el-table-column label="分项成绩" width="120" align="right">
            <template #default="{ row }">{{ formatScore(row.score) }}</template>
          </el-table-column>
          <el-table-column label="备注" min-width="200">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card class="panel" shadow="never">
        <div class="panel-header">
          <div class="panel-title">历次修读记录</div>
          <span class="muted">同课程多次修读时，仅最新有效成绩计入绩点</span>
        </div>
        <el-table
          :data="attempts"
          stripe
          border
          highlight-current-row
          :current-row-key="selectedRecord.id"
          row-key="id"
          @current-change="handleAttemptChange"
        >
          <el-table-column label="学期" prop="termName" width="130" />
          <el-table-column label="总评" width="90" align="right">
            <template #default="{ row }">{{ displayScore(row) }}</template>
          </el-table-column>
          <el-table-column label="等级" width="100" align="center">
            <template #default="{ row }">{{ row.levelResult ? levelLabel(row.levelResult) : '—' }}</template>
          </el-table-column>
          <el-table-column label="绩点" width="80" align="right">
            <template #default="{ row }">{{ formatScore(row.gradePoint) }}</template>
          </el-table-column>
          <el-table-column label="是否通过" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="Number(row.isPass) === 1 ? 'success' : 'danger'" size="small" effect="light">
                {{ Number(row.isPass) === 1 ? '通过' : '未通过' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="成绩性质" width="100">
            <template #default="{ row }">{{ recordTypeLabel(row.recordType) }}</template>
          </el-table-column>
          <el-table-column label="修读次数" width="90" align="center">
            <template #default="{ row }">第 {{ row.attemptNo || 1 }} 次</template>
          </el-table-column>
          <el-table-column label="考试状态" width="100">
            <template #default="{ row }">{{ examStatusLabel(row.examStatus) }}</template>
          </el-table-column>
        </el-table>
      </el-card>
    </template>

    <el-card v-else-if="!loading" class="panel" shadow="never">
      <el-empty description="暂无可查看的成绩记录" :image-size="96" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Back, Refresh } from '@element-plus/icons-vue'
import {
  fetchMyComponents,
  fetchMyGrades,
  type MyComponentRow,
  type MyGradeRow
} from '@/api/grades'
import {
  componentTypeLabel,
  examStatusLabel,
  formatScore,
  levelLabel,
  recordTypeLabel,
  scoreModeLabel
} from '@/utils/gradeLabels'

interface CourseOption {
  courseCode: string
  courseName: string
}

const route = useRoute()
const router = useRouter()

const terms = ref<{ id: string; label: string }[]>([])
const grades = ref<MyGradeRow[]>([])
const components = ref<MyComponentRow[]>([])
const loading = ref(false)

const termId = ref(String(route.query.termId || ''))
const courseCode = ref(String(route.query.courseCode || ''))
const selectedRecordId = ref('')

const courseOptions = computed<CourseOption[]>(() => {
  const source = termId.value ? grades.value.filter((item) => item.termId === termId.value) : grades.value
  const map = new Map<string, CourseOption>()
  for (const item of source) {
    if (!map.has(item.courseCode)) {
      map.set(item.courseCode, { courseCode: item.courseCode, courseName: item.courseName })
    }
  }
  return Array.from(map.values())
})

const attempts = computed(() =>
  grades.value
    .filter((item) => item.courseCode === courseCode.value)
    .sort((left, right) => String(left.termId).localeCompare(String(right.termId)))
)

const selectedRecord = computed(() => {
  if (attempts.value.length === 0) return null
  return attempts.value.find((item) => item.id === selectedRecordId.value) ?? attempts.value[0]
})

const detailComponents = computed(() => {
  const record = selectedRecord.value
  if (!record) return []
  return components.value.filter((item) => item.classCode && item.classCode === record.classCode)
})

function buildTermOptions(): void {
  const seen = new Set<string>()
  const options: { id: string; label: string }[] = []
  for (const item of grades.value) {
    if (!item.termId || seen.has(item.termId)) continue
    seen.add(item.termId)
    options.push({ id: item.termId, label: item.termName || item.termId })
  }
  terms.value = options
}

function displayScore(row: MyGradeRow): string {
  return formatScore(row.archiveScore ?? row.totalScore)
}

function syncCourseSelection(): void {
  const exists = courseOptions.value.some((item) => item.courseCode === courseCode.value)
  if (!exists) {
    courseCode.value = courseOptions.value[0]?.courseCode ?? ''
  }
  syncRecordSelection()
}

function syncRecordSelection(): void {
  const current = attempts.value.find((item) => item.id === selectedRecordId.value)
  if (current) return
  const preferred = attempts.value.find((item) => item.termId === route.query.termId)
  selectedRecordId.value = preferred?.id ?? attempts.value[0]?.id ?? ''
}

function handleTermChange(): void {
  syncCourseSelection()
}

function handleCourseChange(): void {
  selectedRecordId.value = ''
  syncRecordSelection()
}

function handleAttemptChange(row: MyGradeRow | null): void {
  if (row) selectedRecordId.value = row.id
}

async function loadData(): Promise<void> {
  loading.value = true
  try {
    const [gradeRows, componentRows] = await Promise.all([fetchMyGrades(), fetchMyComponents()])
    grades.value = gradeRows
    components.value = componentRows
    buildTermOptions()
    syncCourseSelection()
  } catch {
    grades.value = []
    components.value = []
  } finally {
    loading.value = false
  }
}

function goBack(): void {
  void router.push('/portal/grades')
}

watch(
  () => route.query,
  (query) => {
    termId.value = String(query.termId || '')
    courseCode.value = String(query.courseCode || '')
    syncCourseSelection()
  }
)

onMounted(loadData)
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
  gap: 12px;
  flex-wrap: wrap;
}

.filters-right {
  margin-left: auto;
}

.term-filter {
  width: 200px;
}

.course-filter {
  width: 320px;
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
</style>