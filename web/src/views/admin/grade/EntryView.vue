<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">成绩录入管理</h2>
        <p class="page-subtitle">按学期与教学班录入分项成绩、计算总评并提交审核；管理员可代教师录入与维护。</p>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="grade-tabs">
      <el-tab-pane label="成绩录入" name="entry">
        <GradeEntryPanel mode="admin" />
      </el-tab-pane>

      <el-tab-pane label="成绩台账" name="ledger">
        <el-card class="panel" shadow="never">
          <div class="filters">
            <el-select v-model="query.termId" placeholder="学期" class="filter" clearable @change="handleTermChange">
              <el-option v-for="term in terms" :key="term.id" :label="termLabel(term)" :value="term.id" />
            </el-select>
            <el-select v-model="query.classId" placeholder="教学班" class="filter filter-wide" clearable filterable>
              <el-option
                v-for="item in classOptions"
                :key="item.classId"
                :label="`${item.classCode} · ${item.courseName}`"
                :value="item.classId"
              />
            </el-select>
            <el-select v-model="query.courseId" placeholder="课程" class="filter filter-wide" clearable filterable>
              <el-option
                v-for="item in courseOptions"
                :key="item.id"
                :label="`${item.courseCode} ${item.courseName}`"
                :value="item.id"
              />
            </el-select>
            <el-select v-model="query.status" placeholder="成绩状态" class="filter" clearable>
              <el-option v-for="option in GRADE_STATUS_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
            </el-select>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="RefreshLeft" @click="handleReset">重置</el-button>
            <el-button :icon="Download" :loading="exporting" @click="handleExport">导出 CSV</el-button>
          </div>
        </el-card>

        <div class="summary-grid">
          <div class="summary-item">
            <div class="label">学生人数</div>
            <div class="value">{{ statistics?.studentCount ?? '—' }}</div>
          </div>
          <div class="summary-item">
            <div class="label">平均分</div>
            <div class="value">{{ formatScore(statistics?.avgScore) }}</div>
          </div>
          <div class="summary-item">
            <div class="label">最高分 / 最低分</div>
            <div class="value">
              {{ formatScore(statistics?.maxScore) }} / {{ formatScore(statistics?.minScore) }}
            </div>
          </div>
          <div class="summary-item">
            <div class="label">及格率</div>
            <div class="value">{{ statistics ? formatRate(statistics.passRate) : '—' }}</div>
          </div>
          <div class="summary-item">
            <div class="label">平均绩点</div>
            <div class="value">{{ formatScore(gpaDistribution?.avgGpa) }}</div>
          </div>
        </div>

        <el-card class="panel" shadow="never">
          <div class="panel-header">
            <div class="panel-title">成绩分布</div>
            <span class="muted">统计口径：已发布且有效的百分制成绩</span>
          </div>
          <div class="chart-grid">
            <div class="chart-box">
              <div class="chart-title">总评分数段</div>
              <StatBars :items="scoreBuckets" />
            </div>
            <div class="chart-box">
              <div class="chart-title">绩点分布</div>
              <StatBars :items="gpaBuckets" color="linear-gradient(90deg, #7c5cff, #14b8d4)" />
            </div>
          </div>
          <el-alert
            v-if="statistics && statistics.studentCount === 0"
            class="table-alert"
            type="info"
            show-icon
            :closable="false"
            title="当前筛选条件下暂无百分制已发布成绩"
            description="统计接口仅汇总百分制已发布成绩；等级制课程请直接在台账中查看。"
          />
        </el-card>

        <el-card class="panel" shadow="never">
          <el-table v-loading="loading" :data="records" stripe class="data-table" empty-text="暂无成绩记录">
            <el-table-column label="学号" prop="studentNo" width="120" />
            <el-table-column label="姓名" prop="studentName" width="96" />
            <el-table-column label="课程" prop="courseName" min-width="160" show-overflow-tooltip />
            <el-table-column label="教学班" prop="className" width="130" show-overflow-tooltip />
            <el-table-column label="总评" width="90" align="right">
              <template #default="{ row }">{{ formatScore(row.totalScore) }}</template>
            </el-table-column>
            <el-table-column label="等级" width="90" align="center">
              <template #default="{ row }">{{ levelLabel(row.levelResult) }}</template>
            </el-table-column>
            <el-table-column label="绩点" width="80" align="right">
              <template #default="{ row }">{{ formatScore(row.gradePoint) }}</template>
            </el-table-column>
            <el-table-column label="是否通过" width="90" align="center">
              <template #default="{ row }">{{ passText(row.isPass) }}</template>
            </el-table-column>
            <el-table-column label="成绩性质" width="96" align="center">
              <template #default="{ row }">{{ recordTypeLabel(row.recordType) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="gradeStatusMeta(row.status).type" effect="light" size="small">
                  {{ gradeStatusMeta(row.status).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90" align="center" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openDetail(row)">明细</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pager">
            <el-pagination
              v-model:current-page="page.pageNum"
              v-model:page-size="page.pageSize"
              background
              layout="total, sizes, prev, pager, next"
              :total="page.total"
              :page-sizes="[10, 20, 50, 100]"
              @current-change="loadRecords"
              @size-change="handleSizeChange"
            />
          </div>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <el-drawer v-model="detailVisible" title="成绩明细" size="760px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item v-for="item in detailFields" :key="item.label" :label="item.label">
              {{ item.value }}
            </el-descriptions-item>
          </el-descriptions>
          <div class="drawer-section-title">变更日志</div>
          <el-table :data="detail.logs" size="small" border empty-text="暂无变更日志">
            <el-table-column label="操作" prop="action" width="120" />
            <el-table-column label="操作人" prop="operatorId" width="100" />
            <el-table-column label="时间" width="170">
              <template #default="{ row }">{{ formatDateTimeText(row.operateTime) }}</template>
            </el-table-column>
            <el-table-column label="备注" prop="remark" min-width="160" show-overflow-tooltip />
            <el-table-column label="变更内容" min-width="220">
              <template #default="{ row }">
                <span class="log-text">{{ row.afterJson || row.beforeJson || '—' }}</span>
              </template>
            </el-table-column>
          </el-table>
        </template>
        <el-empty v-else description="未找到成绩明细" :image-size="80" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Download, RefreshLeft, Search } from '@element-plus/icons-vue'
import GradeEntryPanel from '@/components/grade/GradeEntryPanel.vue'
import StatBars from '@/components/grade/StatBars.vue'
import {
  exportGradesCsv,
  fetchGpaDistribution,
  fetchGradeOptions,
  fetchGradeRecordDetail,
  fetchGradeRecords,
  fetchGradeStatistics,
  type GpaDistribution,
  type GradeClassRow,
  type GradeCourseOption,
  type GradeRecordDetail,
  type GradeRecordRow,
  type GradeStatistics,
  type GradeTermOption
} from '@/api/grades'
import {
  GRADE_STATUS_OPTIONS,
  formatDateTimeText,
  formatRate,
  formatScore,
  gradeStatusMeta,
  levelLabel,
  passText,
  recordTypeLabel
} from '@/utils/gradeLabels'
import { exportFilename, saveBlob } from '@/utils/download'

const activeTab = ref('entry')

const terms = ref<GradeTermOption[]>([])
const classOptions = ref<GradeClassRow[]>([])
const courseOptions = ref<GradeCourseOption[]>([])

const query = reactive({
  termId: '',
  classId: '',
  courseId: '',
  status: ''
})

const records = ref<GradeRecordRow[]>([])
const loading = ref(false)
const exporting = ref(false)
const page = reactive({ pageNum: 1, pageSize: 20, total: 0 })

const statistics = ref<GradeStatistics | null>(null)
const gpaDistribution = ref<GpaDistribution | null>(null)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<GradeRecordDetail | null>(null)

const scoreBuckets = computed(() =>
  (statistics.value?.distribution ?? []).map((item) => ({ label: item.bucket, value: Number(item.count) || 0 }))
)

const gpaBuckets = computed(() =>
  (gpaDistribution.value?.buckets ?? []).map((item) => ({ label: item.bucket, value: Number(item.count) || 0 }))
)

const detailFields = computed(() => {
  const item = detail.value
  if (!item) return []
  return [
    { label: '学号', value: item.studentNo || '—' },
    { label: '姓名', value: item.studentName || '—' },
    { label: '课程', value: `${item.courseCode || ''} ${item.courseName || ''}`.trim() || '—' },
    { label: '教学班', value: item.className || '—' },
    { label: '学期', value: item.termName || '—' },
    { label: '成绩模式', value: item.score_mode || '—' },
    { label: '总评', value: formatScore(item.total_score) },
    { label: '等级', value: levelLabel(item.level_result) },
    { label: '绩点', value: formatScore(item.grade_point) },
    { label: '是否通过', value: passText(item.is_pass) },
    { label: '状态', value: gradeStatusMeta(item.status).label },
    { label: '考试状态', value: item.exam_status || '—' },
    { label: '成绩性质', value: recordTypeLabel(item.record_type) },
    { label: '备注', value: item.remark || item.archive_remark || '—' }
  ]
})

function termLabel(term: GradeTermOption): string {
  return term.termCode || `${term.academicYear} 第 ${term.termNo} 学期`
}

async function initialize(): Promise<void> {
  try {
    const options = await fetchGradeOptions()
    terms.value = options.terms
    query.termId = options.classes[0]?.termId || options.terms[0]?.id || ''
    classOptions.value = options.classes
    courseOptions.value = options.courses
  } catch {
    // 错误信息已由 http 层提示。
  }
  if (query.termId) await loadFilterOptions()
  await Promise.all([loadRecords(), loadStatistics()])
}

async function loadFilterOptions(): Promise<void> {
  try {
    const options = await fetchGradeOptions(query.termId)
    classOptions.value = options.classes
    courseOptions.value = options.courses
  } catch {
    classOptions.value = []
    courseOptions.value = []
  }
}

async function handleTermChange(): Promise<void> {
  query.classId = ''
  query.courseId = ''
  await loadFilterOptions()
  await handleSearch()
}

async function loadRecords(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchGradeRecords({
      termId: query.termId || undefined,
      classId: query.classId || undefined,
      courseId: query.courseId || undefined,
      status: query.status || undefined,
      pageNum: page.pageNum,
      pageSize: page.pageSize
    })
    records.value = result.records
    page.total = Number(result.total) || 0
  } catch {
    records.value = []
    page.total = 0
  } finally {
    loading.value = false
  }
}

async function loadStatistics(): Promise<void> {
  const [stats, gpa] = await Promise.allSettled([
    fetchGradeStatistics({
      termId: query.termId || undefined,
      classId: query.classId || undefined,
      courseId: query.courseId || undefined
    }),
    fetchGpaDistribution(query.termId || undefined)
  ])
  statistics.value = stats.status === 'fulfilled' ? stats.value : null
  gpaDistribution.value = gpa.status === 'fulfilled' ? gpa.value : null
}

async function handleSearch(): Promise<void> {
  page.pageNum = 1
  await Promise.all([loadRecords(), loadStatistics()])
}

async function handleReset(): Promise<void> {
  query.classId = ''
  query.courseId = ''
  query.status = ''
  page.pageNum = 1
  await Promise.all([loadRecords(), loadStatistics()])
}

function handleSizeChange(): void {
  page.pageNum = 1
  void loadRecords()
}

async function openDetail(row: GradeRecordRow): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchGradeRecordDetail(row.id)
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    detailLoading.value = false
  }
}

async function handleExport(): Promise<void> {
  exporting.value = true
  try {
    const blob = await exportGradesCsv({
      termId: query.termId || undefined,
      classId: query.classId || undefined,
      courseId: query.courseId || undefined
    })
    saveBlob(blob, exportFilename('成绩台账', 'csv'))
    ElMessage.success('导出成功')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '导出失败')
  } finally {
    exporting.value = false
  }
}

onMounted(initialize)
</script>

<style scoped>
.grade-tabs {
  margin-top: -6px;
}

.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.filter {
  width: 150px;
}

.filter-wide {
  width: 230px;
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

.chart-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 20px;
}

.chart-box {
  padding: 16px;
  border: 1px solid var(--jwc-border);
  border-radius: 14px;
  background: #fbfdff;
}

.chart-title {
  color: var(--jwc-ink);
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 12px;
}

.table-alert {
  margin-top: 14px;
}

.data-table {
  width: 100%;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.detail-body {
  min-height: 180px;
}

.drawer-section-title {
  margin: 20px 0 10px;
  color: var(--jwc-ink);
  font-size: 14px;
  font-weight: 600;
}

.log-text {
  word-break: break-all;
  color: var(--jwc-muted);
  font-size: 12px;
}

@media (max-width: 900px) {
  .filter,
  .filter-wide {
    width: 100%;
  }
}
</style>