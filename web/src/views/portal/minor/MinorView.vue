<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">微专业与辅修</h2>
        <p class="page-subtitle">
          查看可申请的辅修学位 / 辅修专业 / 微专业，提交申请并跟踪审核结果；通过后进入项目选课与学分进度。
        </p>
      </div>
      <div class="heading-actions">
        <el-button @click="goMyMinor()">我的项目</el-button>
        <el-button type="primary" plain @click="goExtends()">延长申请</el-button>
      </div>
    </header>

    <div class="summary-grid">
      <div class="summary-item">
        <span class="label">可申请项目</span>
        <span class="value primary">{{ availablePrograms.length }}</span>
      </div>
      <div class="summary-item">
        <span class="label">我的申请</span>
        <span class="value">{{ myApplications.length }}</span>
      </div>
      <div class="summary-item">
        <span class="label">待审核</span>
        <span class="value">{{ pendingCount }}</span>
      </div>
      <div class="summary-item">
        <span class="label">已通过项目</span>
        <span class="value success">{{ myPrograms.length }}</span>
      </div>
      <div class="summary-item">
        <span class="label">辅修选课记录</span>
        <span class="value muted-value">{{ mySelections.length }}</span>
      </div>
    </div>

    <el-card v-loading="loading" class="section-card" shadow="never">
      <div class="card-header">
        <span>可申请项目</span>
        <span class="card-tip">按累计 GPA 判断资格，申请时间窗口内才可提交</span>
      </div>
      <div v-if="availablePrograms.length > 0" class="program-grid">
        <el-card
          v-for="item in availablePrograms"
          :key="item.id"
          class="program-card"
          shadow="hover"
        >
          <div class="program-top">
            <div class="program-title">{{ item.programName }}</div>
            <el-tag :type="minorProgramType(item.programType).type" effect="light" size="small">
              {{ minorProgramType(item.programType).label }}
            </el-tag>
          </div>
          <div class="program-code">{{ item.programCode }}</div>
          <div class="program-meta">
            <span>要求 {{ item.requiredCredits || '-' }} 学分</span>
            <span>GPA 门槛 {{ item.gpaThreshold || '-' }}</span>
          </div>
          <div class="program-meta">
            <span>{{ formatDateTime(item.applyStartTime) || '-' }}</span>
            <span>至 {{ formatDateTime(item.applyEndTime) || '-' }}</span>
          </div>
          <div v-if="item.description" class="program-desc">{{ item.description }}</div>
          <div class="program-status">
            <el-tag v-if="item.appliedStatus" :type="minorApplyStatus(item.appliedStatus).type" effect="plain" size="small">
              {{ minorApplyStatus(item.appliedStatus).label }}
            </el-tag>
            <span v-else class="cell-sub">尚未申请</span>
            <span v-if="item.gpa" class="cell-sub">
              当前 GPA {{ item.gpa }} / 门槛 {{ item.threshold || item.gpaThreshold || '-' }}
            </span>
          </div>
          <div class="program-actions">
            <el-button size="small" @click="openEligibility(item)">资格检查</el-button>
            <el-button
              size="small"
              type="primary"
              :disabled="item.appliedStatus === 'PENDING' || item.appliedStatus === 'APPROVED'"
              @click="openApply(item)"
            >
              提交申请
            </el-button>
          </div>
        </el-card>
      </div>
      <el-empty v-else description="当前没有可申请的微专业项目" :image-size="90" />
    </el-card>

    <el-card v-loading="loading" class="section-card" shadow="never">
      <div class="card-header">
        <span>我的申请</span>
        <span class="card-tip">待审核状态可撤回后重新修改提交</span>
      </div>
      <el-table :data="myApplications" stripe empty-text="暂无申请记录">
        <el-table-column prop="applyNo" label="申请单号" width="170" show-overflow-tooltip />
        <el-table-column label="申请项目" min-width="190">
          <template #default="{ row }">
            <div class="cell-title">{{ row.programName || '-' }}</div>
            <div class="cell-sub">
              <el-tag :type="minorProgramType(row.programType).type" effect="plain" size="small">
                {{ minorProgramType(row.programType).label }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="申请时 GPA" width="110" align="center">
          <template #default="{ row }">{{ row.gpaSnapshot || '-' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="minorApplyStatus(row.status).type" effect="light" size="small">
              {{ minorApplyStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="审核意见" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PENDING'" link type="danger" @click="withdrawApply(row)">
              撤回
            </el-button>
            <span v-else class="cell-sub">-</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card v-loading="loading" class="section-card" shadow="never">
      <div class="card-header">
        <span>已通过项目</span>
        <span class="card-tip">进入项目后可查看课程、选择教学班并查看学分进度</span>
      </div>
      <div v-if="myPrograms.length > 0" class="program-grid">
        <el-card v-for="item in myPrograms" :key="item.applyId || item.id" class="program-card" shadow="hover">
          <div class="program-top">
            <div class="program-title">{{ item.programName || '-' }}</div>
            <el-tag :type="minorProgramType(item.programType).type" effect="light" size="small">
              {{ minorProgramType(item.programType).label }}
            </el-tag>
          </div>
          <div class="program-code">{{ item.applyNo || '-' }}</div>
          <div class="program-meta">
            <span>要求 {{ item.requiredCredits || '-' }} 学分</span>
            <span>GPA 门槛 {{ item.gpaThreshold || '-' }}</span>
          </div>
          <div class="program-meta">
            <span>通过时间 {{ formatDateTime(item.finishTime) || '-' }}</span>
          </div>
          <div class="program-actions">
            <el-button size="small" type="primary" @click="goMyMinor(item.applyId)">
              进入项目
            </el-button>
            <el-button size="small" @click="openSelectDialog(item)">选课</el-button>
            <el-button size="small" @click="openProgress(item)">学分进度</el-button>
          </div>
        </el-card>
      </div>
      <el-empty v-else description="暂无已通过的辅修项目" :image-size="90" />
    </el-card>

    <el-card v-loading="loading" class="section-card" shadow="never">
      <div class="card-header">
        <span>我的辅修选课</span>
        <span class="card-tip">开课 14 天内可退选（以教学班开课日期为准）</span>
      </div>
      <el-table :data="mySelections" stripe empty-text="尚未选择辅修课程">
        <el-table-column prop="classCode" label="教学班" width="140" show-overflow-tooltip />
        <el-table-column label="课程" min-width="190">
          <template #default="{ row }">
            <div class="cell-title">{{ row.courseName || '-' }}</div>
            <div class="cell-sub">{{ row.courseCode || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="className" label="班级名称" min-width="150" show-overflow-tooltip />
        <el-table-column label="学分" width="80" align="center">
          <template #default="{ row }">{{ row.credits || '-' }}</template>
        </el-table-column>
        <el-table-column label="项目" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.programName || '-' }}</template>
        </el-table-column>
        <el-table-column label="选课时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.selectedTime) || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="minorSelectionStatus(row.status).type" effect="light" size="small">
              {{ minorSelectionStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'SELECTED'" link type="danger" @click="dropSelection(row)">
              退选
            </el-button>
            <span v-else class="cell-sub">-</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="eligibilityVisible" title="资格检查" width="560px" destroy-on-close>
      <div v-if="eligibility" class="eligibility">
        <div class="eligibility-title">{{ eligibility.programName }}</div>
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="项目类型">
            {{ minorProgramType(eligibility.programType).label }}
          </el-descriptions-item>
          <el-descriptions-item label="当前 GPA">
            {{ eligibility.gpa || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="GPA 门槛">
            {{ eligibility.threshold || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="是否满足">
            <el-tag :type="eligibility.eligible ? 'success' : 'danger'" effect="light" size="small">
              {{ eligibility.eligible ? '满足' : '不满足' }}
            </el-tag>
          </el-descriptions-item>
        </el-descriptions>
        <div v-if="eligibility.reasons.length > 0" class="reason-list">
          <div class="reason-title">暂不满足以下条件：</div>
          <ul>
            <li v-for="(reason, index) in eligibility.reasons" :key="index">{{ reason }}</li>
          </ul>
        </div>
        <div v-else class="reason-ok">全部条件满足，可以提交申请。</div>
      </div>
      <template #footer>
        <el-button @click="eligibilityVisible = false">关闭</el-button>
        <el-button
          type="primary"
          :disabled="!eligibility?.eligible || eligibility?.existingStatus === 'PENDING' || eligibility?.existingStatus === 'APPROVED'"
          @click="applyFromEligibility()"
        >
          提交申请
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="applyVisible" title="提交辅修申请" width="560px" destroy-on-close @closed="resetApply">
      <el-form ref="applyFormRef" :model="applyForm" :rules="applyRules" label-width="90px">
        <el-form-item label="申请项目">
          <span class="cell-title">{{ applyProgramName }}</span>
        </el-form-item>
        <el-form-item label="当前 GPA">
          <span>{{ applyProgram?.gpa || '-' }} / 门槛 {{ applyProgram?.threshold || applyProgram?.gpaThreshold || '-' }}</span>
        </el-form-item>
        <el-form-item label="申请说明" prop="remark">
          <el-input
            v-model="applyForm.remark"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="选填：说明申请理由与学习计划"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applying" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="selectVisible" title="辅修选课" width="900px" destroy-on-close>
      <div class="dialog-tip">
        项目：{{ selectProgramName }}；仅可选当前学期已开放、且属于本项目的教学班。
      </div>
      <el-table
        v-loading="selectLoading"
        :data="selectableClasses"
        stripe
        max-height="420"
        empty-text="暂无可选教学班"
      >
        <el-table-column prop="classCode" label="教学班" width="140" show-overflow-tooltip />
        <el-table-column label="课程" min-width="170">
          <template #default="{ row }">
            <div class="cell-title">{{ row.courseName || '-' }}</div>
            <div class="cell-sub">{{ row.courseCode || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="className" label="班级名称" min-width="150" show-overflow-tooltip />
        <el-table-column label="上课时间" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.scheduleText || '-' }}</template>
        </el-table-column>
        <el-table-column label="容量" width="100" align="center">
          <template #default="{ row }">{{ row.selectedCount ?? 0 }} / {{ row.capacity ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="学分" width="80" align="center">
          <template #default="{ row }">{{ row.credit || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button
              link
              type="primary"
              :disabled="Number(row.selectedCount ?? 0) >= Number(row.capacity ?? 0)"
              @click="selectClass(row)"
            >
              选课
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="selectVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="progressVisible" title="学分进度" width="820px" destroy-on-close>
      <div v-if="progress" class="progress-panel">
        <div class="progress-title">{{ progress.programName }}</div>
        <el-progress
          :percentage="progressPercent(progress)"
          :stroke-width="12"
          :color="progressColor(progress)"
        />
        <div class="progress-stats">
          <span>要求 {{ progress.requiredCredits || '-' }} 学分</span>
          <span>已获得 {{ progress.earnedCredits || '-' }} 学分</span>
          <span>修读中 {{ progress.studyingCredits || '-' }} 学分</span>
          <span>还差 {{ progress.gapCredits || '-' }} 学分</span>
        </div>
        <el-table :data="progress.courses" stripe size="small" max-height="320" empty-text="项目尚未配置课程">
          <el-table-column prop="courseCode" label="课程编号" width="120" show-overflow-tooltip />
          <el-table-column prop="courseName" label="课程名称" min-width="180" show-overflow-tooltip />
          <el-table-column label="学期" width="90" align="center">
            <template #default="{ row }">{{ row.termNo ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="学分" width="80" align="center">
            <template #default="{ row }">{{ row.credit || '-' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="minorCourseStatus(row.status).type" effect="light" size="small">
                {{ minorCourseStatus(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <el-button @click="progressVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  dropMinorSelection,
  fetchAvailableMinorPrograms,
  fetchMinorEligibility,
  fetchMinorProgress,
  fetchMyMinorApplications,
  fetchMyMinorPrograms,
  fetchMyMinorSelections,
  fetchSelectableMinorClasses,
  selectMinorCourse,
  submitMinorApplication,
  withdrawMinorApplication
} from '@/api/minor'
import type {
  MinorApplyRow,
  MinorAvailableProgram,
  MinorClassRow,
  MinorEligibility,
  MinorProgress,
  MinorSelectionRow
} from '@/api/minor'
import { formatDateTime } from '@/utils/teachingLabels'
import {
  minorApplyStatus,
  minorCourseStatus,
  minorProgramType,
  minorSelectionStatus
} from '@/utils/minorLabels'

defineOptions({ name: 'PortalMinorView' })

const router = useRouter()

const loading = ref(false)
const availablePrograms = ref<MinorAvailableProgram[]>([])
const myApplications = ref<MinorApplyRow[]>([])
const myPrograms = ref<MinorApplyRow[]>([])
const mySelections = ref<MinorSelectionRow[]>([])

const pendingCount = computed(
  () => myApplications.value.filter((item) => item.status === 'PENDING').length
)

// ---------------------------------------------------------------------------
// 数据加载
// ---------------------------------------------------------------------------

async function load() {
  loading.value = true
  try {
    const [available, applies, programs, selections] = await Promise.all([
      fetchAvailableMinorPrograms(),
      fetchMyMinorApplications(),
      fetchMyMinorPrograms(),
      fetchMyMinorSelections()
    ])
    availablePrograms.value = available
    myApplications.value = applies
    myPrograms.value = programs
    mySelections.value = selections
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.value = false
  }
}

// ---------------------------------------------------------------------------
// 资格检查
// ---------------------------------------------------------------------------

const eligibilityVisible = ref(false)
const eligibility = ref<MinorEligibility | null>(null)
const eligibilityProgram = ref<MinorAvailableProgram | null>(null)

async function openEligibility(program: MinorAvailableProgram) {
  eligibilityProgram.value = program
  eligibility.value = null
  eligibilityVisible.value = true
  try {
    eligibility.value = await fetchMinorEligibility(program.id)
  } catch {
    // 错误提示由 http 层统一处理
  }
}

function applyFromEligibility() {
  const program = eligibilityProgram.value
  if (!program) return
  eligibilityVisible.value = false
  openApply(program)
}

// ---------------------------------------------------------------------------
// 提交申请
// ---------------------------------------------------------------------------

const applyVisible = ref(false)
const applying = ref(false)
const applyFormRef = ref<FormInstance>()
const applyProgram = ref<MinorAvailableProgram | null>(null)
const applyForm = reactive({ remark: '' })

const applyRules: FormRules = {
  remark: [{ max: 500, message: '申请说明不能超过 500 字', trigger: 'blur' }]
}

const applyProgramName = computed(() => applyProgram.value?.programName ?? '')

function openApply(program: MinorAvailableProgram) {
  applyProgram.value = program
  applyForm.remark = ''
  applyVisible.value = true
}

function resetApply() {
  applyProgram.value = null
  applyForm.remark = ''
  applyFormRef.value?.clearValidate()
}

async function submitApply() {
  const program = applyProgram.value
  if (!program) return
  const valid = await applyFormRef.value?.validate().catch(() => false)
  if (!valid) return
  applying.value = true
  try {
    await submitMinorApplication({
      programId: program.id,
      remark: applyForm.remark.trim() || undefined
    })
    ElMessage.success('申请已提交，请等待审核')
    applyVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    applying.value = false
  }
}

async function withdrawApply(row: MinorApplyRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定撤回「${row.programName || '该辅修项目'}」的申请吗？撤回后可重新提交。`,
    '撤回申请',
    { type: 'warning', confirmButtonText: '撤回', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await withdrawMinorApplication(row.id)
    ElMessage.success('申请已撤回')
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

// ---------------------------------------------------------------------------
// 选课 / 退选
// ---------------------------------------------------------------------------

const selectVisible = ref(false)
const selectLoading = ref(false)
const selectableClasses = ref<MinorClassRow[]>([])
const selectApplyId = ref('')
const selectProgramName = ref('')
const selectingClassId = ref('')

async function openSelectDialog(program: MinorApplyRow) {
  const applyId = program.applyId || program.id
  selectApplyId.value = applyId
  selectProgramName.value = program.programName || ''
  selectableClasses.value = []
  selectVisible.value = true
  selectLoading.value = true
  try {
    selectableClasses.value = await fetchSelectableMinorClasses(applyId)
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    selectLoading.value = false
  }
}

async function selectClass(row: MinorClassRow) {
  if (!selectApplyId.value) return
  selectingClassId.value = row.id
  try {
    await selectMinorCourse({ applyId: selectApplyId.value, classId: row.id })
    ElMessage.success('选课成功')
    selectableClasses.value = await fetchSelectableMinorClasses(selectApplyId.value)
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    selectingClassId.value = ''
  }
}

async function dropSelection(row: MinorSelectionRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定退选「${row.courseName || row.className || '该教学班'}」吗？开课 14 天后不可退选。`,
    '退选确认',
    { type: 'warning', confirmButtonText: '退选', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await dropMinorSelection(row.id)
    ElMessage.success('已退选')
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

// ---------------------------------------------------------------------------
// 学分进度
// ---------------------------------------------------------------------------

const progressVisible = ref(false)
const progress = ref<MinorProgress | null>(null)

async function openProgress(program: MinorApplyRow) {
  const applyId = program.applyId || program.id
  progress.value = null
  progressVisible.value = true
  try {
    progress.value = await fetchMinorProgress(applyId)
  } catch {
    // 错误提示由 http 层统一处理
  }
}

function progressPercent(data: MinorProgress): number {
  const rate = Number(data.completionRate)
  if (!Number.isFinite(rate)) return 0
  return Math.min(100, Math.max(0, Math.round(rate * 10) / 10))
}

function progressColor(data: MinorProgress): string {
  return progressPercent(data) >= 100 ? '#22c55e' : '#2f6bff'
}

// ---------------------------------------------------------------------------
// 跳转
// ---------------------------------------------------------------------------

function goMyMinor(applyId?: string) {
  void router.push({ path: '/portal/minor/my', query: applyId ? { applyId } : {} })
}

function goExtends() {
  void router.push('/portal/minor/extends')
}

onMounted(() => {
  void load()
})
</script>

<style scoped>
.section-card {
  margin-top: 20px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
  box-shadow: var(--jwc-shadow);
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  color: var(--jwc-ink);
  font-size: 15px;
  font-weight: 700;
}

.card-tip {
  color: var(--jwc-muted);
  font-size: 12px;
  font-weight: 400;
}

.program-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}

.program-card {
  border: 1px solid var(--jwc-border);
  border-radius: 16px;
  transition: transform 0.2s ease;
}

.program-card:hover {
  transform: translateY(-2px);
}

.program-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.program-title {
  color: var(--jwc-ink);
  font-size: 15px;
  font-weight: 700;
}

.program-code {
  margin-top: 4px;
  color: var(--jwc-muted);
  font-size: 12px;
}

.program-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  margin-top: 8px;
  color: var(--jwc-text);
  font-size: 12px;
}

.program-desc {
  margin-top: 8px;
  color: var(--jwc-muted);
  font-size: 12px;
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.program-status {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 10px;
}

.program-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 12px;
}

.cell-title {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
  line-height: 1.6;
}

.muted-value {
  color: var(--jwc-muted);
}

.eligibility-title {
  margin-bottom: 12px;
  color: var(--jwc-ink);
  font-size: 15px;
  font-weight: 700;
}

.reason-list {
  margin-top: 14px;
  padding: 12px 16px;
  border-radius: 12px;
  background: rgba(239, 68, 68, 0.06);
  color: #b91c1c;
  font-size: 13px;
}

.reason-title {
  font-weight: 600;
}

.reason-list ul {
  margin: 6px 0 0;
  padding-left: 18px;
}

.reason-ok {
  margin-top: 14px;
  padding: 12px 16px;
  border-radius: 12px;
  background: rgba(34, 197, 94, 0.08);
  color: #15803d;
  font-size: 13px;
}

.dialog-tip {
  margin-bottom: 12px;
  color: var(--jwc-muted);
  font-size: 12px;
}

.progress-title {
  margin-bottom: 14px;
  color: var(--jwc-ink);
  font-size: 15px;
  font-weight: 700;
}

.progress-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 20px;
  margin: 14px 0;
  color: var(--jwc-text);
  font-size: 13px;
}

.progress-panel :deep(.el-table) {
  margin-top: 6px;
}
</style>