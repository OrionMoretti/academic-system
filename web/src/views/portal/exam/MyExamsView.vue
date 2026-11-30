<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的考试</h2>
        <p class="page-subtitle">查看考试安排、考场座位与准考证信息，并在线提交补考、缓考申请。</p>
      </div>
      <div class="heading-actions">
        <el-button :icon="Refresh" :loading="examsLoading" @click="loadMyExams">刷新考试</el-button>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="exam-tabs">
      <!-- ==================== 我的考试 ==================== -->
      <el-tab-pane label="我的考试" name="exams">
        <div class="summary-grid">
          <div class="summary-item">
            <div class="label">考试总场次</div>
            <div class="value primary">{{ exams.length }}</div>
          </div>
          <div class="summary-item">
            <div class="label">待考</div>
            <div class="value">{{ upcomingCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">已结束</div>
            <div class="value">{{ finishedCount }}</div>
          </div>
          <div class="summary-item">
            <div class="label">状态异常</div>
            <div class="value warning">{{ abnormalCount }}</div>
          </div>
        </div>

        <el-card class="panel" shadow="never">
          <div class="filters">
            <el-select v-model="examQuery.examType" placeholder="全部考试类型" class="filter" clearable>
              <el-option v-for="option in EXAM_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
            </el-select>
            <el-input v-model="examQuery.keyword" placeholder="考试名称 / 课程 / 考场" class="filter filter-wide" clearable />
            <el-button :icon="RefreshLeft" @click="handleExamReset">重置</el-button>
          </div>

          <el-empty v-if="!examsLoading && filteredExams.length === 0" description="暂无考试安排" :image-size="90" />
          <el-table
            v-else
            v-loading="examsLoading"
            :data="filteredExams"
            stripe
            class="data-table"
            empty-text="暂无考试安排"
          >
            <el-table-column label="考试名称" min-width="190" show-overflow-tooltip>
              <template #default="{ row }">
                <div>{{ row.examName }}</div>
                <div class="muted">{{ row.courseName || '-' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="类型" width="90">
              <template #default="{ row }">
                <el-tag :type="examTypeTagType(row.examType)" effect="plain" size="small">
                  {{ EXAM_TYPE_LABELS[row.examType as ExamType] || row.examType }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="examDate" label="考试日期" width="110" />
            <el-table-column label="考试时间" width="120">
              <template #default="{ row }">{{ row.startTime }} - {{ row.endTime }}</template>
            </el-table-column>
            <el-table-column label="考场" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ row.buildingName || '' }}{{ row.roomNo || '-' }}</template>
            </el-table-column>
            <el-table-column label="座位号" width="80">
              <template #default="{ row }">{{ row.seatNo || '-' }}</template>
            </el-table-column>
            <el-table-column label="准考证号" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ row.admissionNo || '-' }}</template>
            </el-table-column>
            <el-table-column label="考试状态" width="100">
              <template #default="{ row }">
                <el-tag :type="examStudentStatusTagType(row.examStatus)" effect="light" size="small">
                  {{ EXAM_STUDENT_STATUS_LABELS[row.examStatus] || row.examStatus || '-' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="安排状态" width="100">
              <template #default="{ row }">
                <el-tag :type="examStatusTagType(row.status)" effect="light" size="small">
                  {{ EXAM_STATUS_LABELS[row.status as ExamStatus] || row.status }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>

      <!-- ==================== 补缓考申请 ==================== -->
      <el-tab-pane label="补缓考申请" name="specials">
        <el-card class="panel" shadow="never">
          <template #header>
            <div class="panel-header">
              <span>可申请项目</span>
              <el-radio-group v-model="eligibleType" size="small" @change="handleEligibleTypeChange">
                <el-radio-button value="MAKEUP">补考申请</el-radio-button>
                <el-radio-button value="DELAY">缓考申请</el-radio-button>
              </el-radio-group>
            </div>
          </template>

          <div v-loading="eligibleLoading">
            <template v-if="eligibleType === 'MAKEUP'">
              <el-empty v-if="makeupEligible.length === 0" description="暂无可报名的补考课程" :image-size="80" />
              <el-table v-else :data="makeupEligible" stripe class="data-table" empty-text="暂无可报名的补考课程">
                <el-table-column prop="courseName" label="课程" min-width="180" show-overflow-tooltip />
                <el-table-column prop="courseCode" label="课程代码" width="130" />
                <el-table-column prop="classCode" label="教学班" min-width="150" show-overflow-tooltip />
                <el-table-column label="上学期成绩" width="110">
                  <template #default="{ row }">
                    <span class="score-text">{{ row.totalScore ?? '-' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="110" fixed="right">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="openMakeupApply(row)">申请补考</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </template>
            <template v-else>
              <el-empty v-if="delayEligible.length === 0" description="暂无可申请缓考的考试" :image-size="80" />
              <el-table v-else :data="delayEligible" stripe class="data-table" empty-text="暂无可申请缓考的考试">
                <el-table-column prop="examName" label="考试名称" min-width="200" show-overflow-tooltip />
                <el-table-column prop="courseName" label="课程" min-width="160" show-overflow-tooltip />
                <el-table-column prop="examDate" label="考试日期" width="120" />
                <el-table-column label="考试时间" width="130">
                  <template #default="{ row }">{{ row.startTime }} - {{ row.endTime }}</template>
                </el-table-column>
                <el-table-column label="剩余天数" width="110">
                  <template #default="{ row }">
                    <el-tag :type="Number(row.daysLeft) <= 3 ? 'danger' : 'info'" effect="light" size="small">
                      {{ row.daysLeft }} 天
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="110" fixed="right">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="openDelayApply(row)">申请缓考</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </template>
          </div>
        </el-card>

        <el-card class="panel" shadow="never">
          <template #header>
            <div class="panel-header">
              <span>我的申请记录</span>
              <el-button size="small" :icon="Refresh" :loading="applicationsLoading" @click="loadApplications">刷新</el-button>
            </div>
          </template>

          <el-empty v-if="!applicationsLoading && applications.length === 0" description="暂无补缓考申请记录" :image-size="80" />
          <template v-else>
            <el-table v-loading="applicationsLoading" :data="applications" stripe class="data-table" empty-text="暂无补缓考申请记录">
              <el-table-column prop="applyNo" label="申请编号" min-width="160" show-overflow-tooltip />
              <el-table-column label="类型" width="90">
                <template #default="{ row }">
                  <el-tag :type="row.applyType === 'MAKEUP' ? 'primary' : 'warning'" effect="plain" size="small">
                    {{ SPECIAL_TYPE_LABELS[row.applyType as SpecialApplyType] || row.applyType }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="课程 / 考试" min-width="200" show-overflow-tooltip>
                <template #default="{ row }">
                  <div>{{ row.courseName || '-' }}</div>
                  <div class="muted">{{ row.examName || row.classCode || '' }}</div>
                </template>
              </el-table-column>
              <el-table-column prop="reason" label="申请原因" min-width="180" show-overflow-tooltip />
              <el-table-column label="申请时间" width="160">
                <template #default="{ row }">{{ formatDateTime(row.applyTime) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  <el-tag :type="specialStatusTagType(row.status)" effect="light" size="small">
                    {{ SPECIAL_STATUS_LABELS[row.status as SpecialApplyStatus] || row.status }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="审核意见" min-width="160" show-overflow-tooltip>
                <template #default="{ row }">{{ row.auditComment || '-' }}</template>
              </el-table-column>
              <el-table-column label="操作" width="100" fixed="right">
                <template #default="{ row }">
                  <el-button v-if="row.status === 'PENDING'" link type="danger" @click="handleWithdraw(row)">撤回</el-button>
                  <span v-else class="muted">-</span>
                </template>
              </el-table-column>
            </el-table>

            <div class="pager">
              <el-pagination
                v-model:current-page="applyPage.pageNum"
                v-model:page-size="applyPage.pageSize"
                :total="applyPage.total"
                :page-sizes="[10, 20, 50]"
                layout="total, sizes, prev, pager, next"
                background
                @current-change="loadApplications"
                @size-change="handleApplySizeChange"
              />
            </div>
          </template>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 提交补缓考申请 -->
    <el-dialog v-model="applyVisible" :title="applyDialogTitle" width="560px" destroy-on-close>
      <div class="apply-summary">
        <template v-if="applyType === 'MAKEUP' && selectedMakeup">
          <div class="apply-title">{{ selectedMakeup.courseName }}</div>
          <div class="muted">教学班：{{ selectedMakeup.classCode }} · 上学期成绩：{{ selectedMakeup.totalScore ?? '-' }}</div>
        </template>
        <template v-else-if="applyType === 'DELAY' && selectedDelay">
          <div class="apply-title">{{ selectedDelay.examName }}</div>
          <div class="muted">
            考试时间：{{ selectedDelay.examDate }} {{ selectedDelay.startTime }} - {{ selectedDelay.endTime }} ·
            课程：{{ selectedDelay.courseName || '-' }}
          </div>
        </template>
      </div>
      <el-form label-width="90px">
        <el-form-item label="申请原因" required>
          <el-input
            v-model="applyReason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="请填写补考 / 缓考原因，提交后由教务审核"
          />
        </el-form-item>
        <el-form-item v-if="applyType === 'DELAY'" label="提示">
          <span class="muted">缓考需在考试开始前 3 天提交，每学期最多申请 3 门课程。</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applying" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
/**
 * 学生端 - 我的考试。
 * 展示本人考试安排、考场座位与准考证信息；提供补考 / 缓考可申请项目查询、在线申请与申请记录管理。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, RefreshLeft } from '@element-plus/icons-vue'
import { fetchCurrentTerm } from '@/api/base'
import {
  createSpecialApply,
  fetchMyExams,
  fetchSpecialApplies,
  fetchSpecialEligible,
  withdrawSpecialApply,
  EXAM_STATUS_LABELS,
  EXAM_STUDENT_STATUS_LABELS,
  EXAM_TYPE_LABELS,
  SPECIAL_STATUS_LABELS,
  SPECIAL_TYPE_LABELS,
  type ExamStatus,
  type ExamType,
  type MyExamRow,
  type SpecialApplyRow,
  type SpecialApplyStatus,
  type SpecialApplyType,
  type SpecialEligibleDelay,
  type SpecialEligibleMakeup
} from '@/api/exams'

/** 考试类型筛选项 */
const EXAM_TYPE_OPTIONS: Array<{ value: ExamType; label: string }> = [
  { value: 'FINAL', label: EXAM_TYPE_LABELS.FINAL },
  { value: 'MAKEUP', label: EXAM_TYPE_LABELS.MAKEUP },
  { value: 'DELAYED', label: EXAM_TYPE_LABELS.DELAYED },
  { value: 'UNIFIED', label: EXAM_TYPE_LABELS.UNIFIED }
]

const activeTab = ref<'exams' | 'specials'>('exams')

/* ------------------------------ 我的考试 ------------------------------ */
const examsLoading = ref(false)
const exams = ref<MyExamRow[]>([])
const examQuery = reactive({ examType: '', keyword: '' })
const currentTermId = ref('')

/** 本地筛选后的考试列表 */
const filteredExams = computed(() => {
  const keyword = examQuery.keyword.trim().toLowerCase()
  return exams.value.filter((row) => {
    if (examQuery.examType && row.examType !== examQuery.examType) return false
    if (!keyword) return true
    return [row.examName, row.courseName, row.examNo, row.roomNo, row.buildingName]
      .filter((value): value is string => Boolean(value))
      .some((value) => value.toLowerCase().includes(keyword))
  })
})

const upcomingCount = computed(() => exams.value.filter((row) => row.status === 'PUBLISHED').length)
const finishedCount = computed(() => exams.value.filter((row) => row.status === 'FINISHED').length)
/** 异常状态场次：旷考、缓考、作弊等 */
const abnormalCount = computed(() => exams.value.filter((row) => row.examStatus && row.examStatus !== 'NORMAL').length)

/** 重置考试筛选 */
function handleExamReset(): void {
  examQuery.examType = ''
  examQuery.keyword = ''
}

/** 加载我的考试 */
async function loadMyExams(): Promise<void> {
  examsLoading.value = true
  try {
    exams.value = await fetchMyExams()
  } catch {
    exams.value = []
  } finally {
    examsLoading.value = false
  }
}

/* ------------------------------ 补缓考可申请项目 ------------------------------ */
const eligibleType = ref<SpecialApplyType>('MAKEUP')
const eligibleLoading = ref(false)
const makeupEligible = ref<SpecialEligibleMakeup[]>([])
const delayEligible = ref<SpecialEligibleDelay[]>([])

/** 加载当前类型的可申请项目 */
async function loadEligible(): Promise<void> {
  eligibleLoading.value = true
  try {
    if (eligibleType.value === 'MAKEUP') {
      makeupEligible.value = (await fetchSpecialEligible('MAKEUP')) as SpecialEligibleMakeup[]
    } else {
      delayEligible.value = (await fetchSpecialEligible('DELAY')) as SpecialEligibleDelay[]
    }
  } catch {
    if (eligibleType.value === 'MAKEUP') makeupEligible.value = []
    else delayEligible.value = []
  } finally {
    eligibleLoading.value = false
  }
}

/** 切换可申请类型 */
async function handleEligibleTypeChange(): Promise<void> {
  await loadEligible()
}

/* ------------------------------ 我的申请记录 ------------------------------ */
const applicationsLoading = ref(false)
const applications = ref<SpecialApplyRow[]>([])
const applyPage = reactive({ pageNum: 1, pageSize: 10, total: 0 })

/** 加载我的补缓考申请 */
async function loadApplications(): Promise<void> {
  applicationsLoading.value = true
  try {
    const result = await fetchSpecialApplies({ pageNum: applyPage.pageNum, pageSize: applyPage.pageSize })
    applications.value = result.records
    applyPage.total = Number(result.total) || 0
  } catch {
    applications.value = []
    applyPage.total = 0
  } finally {
    applicationsLoading.value = false
  }
}

/** 申请分页大小变化 */
async function handleApplySizeChange(): Promise<void> {
  applyPage.pageNum = 1
  await loadApplications()
}

/* ------------------------------ 申请弹窗 ------------------------------ */
const applyVisible = ref(false)
const applying = ref(false)
const applyType = ref<SpecialApplyType>('MAKEUP')
const applyReason = ref('')
const selectedMakeup = ref<SpecialEligibleMakeup | null>(null)
const selectedDelay = ref<SpecialEligibleDelay | null>(null)

const applyDialogTitle = computed(() => (applyType.value === 'MAKEUP' ? '提交补考申请' : '提交缓考申请'))

/** 打开补考申请弹窗 */
function openMakeupApply(row: SpecialEligibleMakeup): void {
  applyType.value = 'MAKEUP'
  selectedMakeup.value = row
  selectedDelay.value = null
  applyReason.value = ''
  applyVisible.value = true
}

/** 打开缓考申请弹窗 */
function openDelayApply(row: SpecialEligibleDelay): void {
  applyType.value = 'DELAY'
  selectedDelay.value = row
  selectedMakeup.value = null
  applyReason.value = ''
  applyVisible.value = true
}

/** 提交补缓考申请 */
async function submitApply(): Promise<void> {
  const reason = applyReason.value.trim()
  if (!reason) {
    ElMessage.warning('请填写申请原因')
    return
  }
  if (applyType.value === 'DELAY' && !selectedDelay.value) {
    ElMessage.warning('缓考考试信息缺失，请刷新后重试')
    return
  }
  applying.value = true
  try {
    if (applyType.value === 'MAKEUP' && selectedMakeup.value) {
      await createSpecialApply({
        classId: selectedMakeup.value.classId,
        termId: selectedMakeup.value.termId,
        applyType: 'MAKEUP',
        reason
      })
      ElMessage.success('补考申请已提交，请等待教务审核')
    } else if (applyType.value === 'DELAY' && selectedDelay.value) {
      // 缓考可申请列表未返回学期 ID，这里使用当前学期作为申请学期
      if (!currentTermId.value) {
        const current = await fetchCurrentTerm()
        currentTermId.value = current?.id ?? ''
      }
      if (!currentTermId.value) {
        ElMessage.error('未获取到当前学期，暂时无法提交缓考申请')
        return
      }
      await createSpecialApply({
        classId: selectedDelay.value.classId,
        termId: currentTermId.value,
        applyType: 'DELAY',
        examId: selectedDelay.value.examId,
        reason
      })
      ElMessage.success('缓考申请已提交，请等待教务审核')
    }
    applyVisible.value = false
    await Promise.all([loadApplications(), loadEligible()])
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    applying.value = false
  }
}

/** 撤回申请 */
async function handleWithdraw(row: SpecialApplyRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`确定撤回申请「${row.applyNo}」吗？撤回后如需补考 / 缓考需重新申请。`, '撤回确认', {
      type: 'warning',
      confirmButtonText: '撤回',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await withdrawSpecialApply(row.id)
    ElMessage.success('申请已撤回')
    await Promise.all([loadApplications(), loadEligible()])
  } catch {
    // 错误提示由 http 层统一处理
  }
}

/* ------------------------------ 标签与格式化 ------------------------------ */
/** 考试类型标签颜色 */
function examTypeTagType(value: string): '' | 'success' | 'warning' | 'info' {
  if (value === 'FINAL') return ''
  if (value === 'MAKEUP') return 'warning'
  if (value === 'DELAYED') return 'success'
  return 'info'
}

/** 安排状态标签颜色 */
function examStatusTagType(value: string): '' | 'success' | 'warning' | 'info' | 'danger' {
  if (value === 'PUBLISHED') return 'success'
  if (value === 'DRAFT') return 'info'
  if (value === 'CANCELED') return 'danger'
  return 'warning'
}

/** 考试学生状态标签颜色 */
function examStudentStatusTagType(value: string): '' | 'success' | 'warning' | 'info' | 'danger' {
  if (value === 'NORMAL') return ''
  if (value === 'CHEAT') return 'danger'
  if (value === 'ABSENT') return 'warning'
  return 'info'
}

/** 补缓考状态标签颜色 */
function specialStatusTagType(value: string): '' | 'success' | 'warning' | 'info' | 'danger' {
  if (value === 'APPROVED') return 'success'
  if (value === 'PENDING') return 'warning'
  if (value === 'REJECTED') return 'danger'
  return 'info'
}

/** 时间只展示到分钟 */
function formatDateTime(value: string): string {
  if (!value) return '-'
  return value.length > 16 ? value.slice(0, 16) : value
}

onMounted(async () => {
  await Promise.all([loadMyExams(), loadEligible(), loadApplications()])
  try {
    const current = await fetchCurrentTerm()
    currentTermId.value = current?.id ?? ''
  } catch {
    currentTermId.value = ''
  }
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.exam-tabs {
  margin-top: 4px;
}

.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  color: var(--jwc-ink);
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.filter {
  width: 170px;
}

.filter-wide {
  width: 260px;
}

.data-table {
  width: 100%;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.score-text {
  font-weight: 700;
  color: var(--jwc-brand);
}

.value.warning {
  color: #d97706;
}

.apply-summary {
  margin-bottom: 16px;
  padding: 14px 16px;
  border-radius: 12px;
  background: linear-gradient(120deg, rgba(47, 107, 255, 0.08), rgba(20, 184, 212, 0.08));
}

.apply-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--jwc-ink);
  margin-bottom: 6px;
}

@media (max-width: 900px) {
  .filter,
  .filter-wide {
    width: 100%;
  }
}
</style>