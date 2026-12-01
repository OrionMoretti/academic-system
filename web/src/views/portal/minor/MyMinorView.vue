<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">我的辅修项目</h2>
        <p class="page-subtitle">
          查看已通过项目的课程设置、选择教学班、查看学分进度；达到最长修读年限前可提交延长申请。
        </p>
      </div>
      <div class="heading-actions">
        <el-button @click="goMinor()">微专业中心</el-button>
        <el-button type="primary" plain @click="goExtends()">延长申请</el-button>
      </div>
    </header>

    <el-empty
      v-if="!loading && programs.length === 0"
      description="暂无已通过的微专业 / 辅修项目"
      :image-size="110"
    >
      <el-button type="primary" @click="goMinor()">去申请</el-button>
    </el-empty>

    <template v-else>
      <el-card v-loading="loading" class="section-card" shadow="never">
        <el-tabs v-model="activeApplyId" @tab-change="handleTabChange">
          <el-tab-pane
            v-for="item in programs"
            :key="item.applyId || item.id"
            :label="item.programName || '未命名项目'"
            :name="item.applyId || item.id"
          />
        </el-tabs>

        <div v-if="currentProgram" class="program-overview">
          <div class="program-main">
            <div class="program-name-row">
              <span class="program-name">{{ currentProgram.programName || '-' }}</span>
              <el-tag :type="minorProgramType(currentProgram.programType).type" effect="light" size="small">
                {{ minorProgramType(currentProgram.programType).label }}
              </el-tag>
              <el-tag :type="minorProgramStatus(currentProgram.programStatus || currentProgram.status).type" effect="plain" size="small">
                {{ minorProgramStatus(currentProgram.programStatus || currentProgram.status).label }}
              </el-tag>
            </div>
            <div class="program-meta">
              <span>申请单号：{{ currentProgram.applyNo || '-' }}</span>
              <span>申请时 GPA：{{ currentProgram.gpaSnapshot || '-' }}</span>
              <span>通过时间：{{ formatDateTime(currentProgram.finishTime) || '-' }}</span>
            </div>
          </div>
          <div class="program-actions">
            <el-button type="primary" @click="openSelectDialog()">选择教学班</el-button>
            <el-button :loading="extending" @click="openExtendDialog()">延长申请</el-button>
          </div>
        </div>
      </el-card>

      <div v-loading="detailLoading" class="summary-grid">
        <div class="summary-item">
          <span class="label">要求学分</span>
          <span class="value">{{ progress?.requiredCredits ?? currentProgram?.requiredCredits ?? '-' }}</span>
        </div>
        <div class="summary-item">
          <span class="label">已获得学分</span>
          <span class="value success">{{ progress?.earnedCredits ?? '-' }}</span>
        </div>
        <div class="summary-item">
          <span class="label">修读中学分</span>
          <span class="value primary">{{ progress?.studyingCredits ?? '-' }}</span>
        </div>
        <div class="summary-item">
          <span class="label">还差学分</span>
          <span class="value danger">{{ progress?.gapCredits ?? '-' }}</span>
        </div>
        <div class="summary-item">
          <span class="label">完成度</span>
          <span class="value muted-value">{{ progressPercent(progress) }}%</span>
        </div>
      </div>

      <el-card v-loading="detailLoading" class="section-card" shadow="never">
        <div class="card-header">
          <span>项目课程与学分进度</span>
          <span class="card-tip">已通过课程计入辅修学分，成绩由教务系统统一同步</span>
        </div>
        <el-progress
          :percentage="progressPercent(progress)"
          :stroke-width="10"
          :color="progressPercent(progress) >= 100 ? '#22c55e' : '#2f6bff'"
        />
        <el-table
          class="course-table"
          :data="progress?.courses ?? []"
          stripe
          empty-text="该项目尚未配置课程"
        >
          <el-table-column prop="courseCode" label="课程编号" width="130" show-overflow-tooltip />
          <el-table-column prop="courseName" label="课程名称" min-width="190" show-overflow-tooltip />
          <el-table-column label="建议学期" width="100" align="center">
            <template #default="{ row }">{{ termNoText(row.termNo) }}</template>
          </el-table-column>
          <el-table-column label="学分" width="90" align="center">
            <template #default="{ row }">{{ creditText(row.credit) }}</template>
          </el-table-column>
          <el-table-column label="考核方式" width="100" align="center">
            <template #default="{ row }">{{ assessTypeLabel(row.assessType).label }}</template>
          </el-table-column>
          <el-table-column label="我的修读状态" width="130">
            <template #default="{ row }">
              <el-tag :type="minorCourseStatus(row.status).type" effect="light" size="small">
                {{ minorCourseStatus(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card v-loading="detailLoading" class="section-card" shadow="never">
        <div class="card-header">
          <span>可选教学班</span>
          <span class="card-tip">当前学期已开放、属于本项目的辅修教学班</span>
        </div>
        <el-table :data="selectableClasses" stripe empty-text="暂无可选教学班">
          <el-table-column prop="classCode" label="教学班" width="140" show-overflow-tooltip />
          <el-table-column label="课程" min-width="180">
            <template #default="{ row }">
              <div class="cell-title">{{ row.courseName || '-' }}</div>
              <div class="cell-sub">{{ row.courseCode || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="className" label="班级名称" min-width="140" show-overflow-tooltip />
          <el-table-column label="上课时间" min-width="190" show-overflow-tooltip>
            <template #default="{ row }">{{ row.scheduleText || '-' }}</template>
          </el-table-column>
          <el-table-column label="容量" width="95" align="center">
            <template #default="{ row }">{{ row.selectedCount ?? 0 }} / {{ row.capacity ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="学分" width="85" align="center">
            <template #default="{ row }">{{ creditText(row.credit) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button
                link
                type="primary"
                :loading="selectingId === row.id"
                :disabled="isClassFull(row)"
                @click="selectClass(row)"
              >
                选课
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card v-loading="detailLoading" class="section-card" shadow="never">
        <div class="card-header">
          <span>我的选课</span>
          <span class="card-tip">开课 14 天内可退选（以教学班开课日期为准）</span>
        </div>
        <el-table :data="currentSelections" stripe empty-text="尚未选择辅修课程">
          <el-table-column prop="classCode" label="教学班" width="140" show-overflow-tooltip />
          <el-table-column label="课程" min-width="180">
            <template #default="{ row }">
              <div class="cell-title">{{ row.courseName || '-' }}</div>
              <div class="cell-sub">{{ row.courseCode || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="className" label="班级名称" min-width="140" show-overflow-tooltip />
          <el-table-column label="学分" width="85" align="center">
            <template #default="{ row }">{{ creditText(row.credits) }}</template>
          </el-table-column>
          <el-table-column label="选课时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.selectedTime) || '-' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="{ row }">
              <el-tag :type="minorSelectionStatus(row.status).type" effect="light" size="small">
                {{ minorSelectionStatus(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="85" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="row.status === 'SELECTED'"
                link
                type="danger"
                :loading="droppingId === row.id"
                @click="dropSelection(row)"
              >
                退选
              </el-button>
              <span v-else class="cell-sub">-</span>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </template>

    <el-dialog v-model="selectVisible" title="选择教学班" width="900px" destroy-on-close>
      <el-table v-loading="selectLoading" :data="selectableClasses" stripe max-height="420" empty-text="暂无可选教学班">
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
        <el-table-column label="容量" width="95" align="center">
          <template #default="{ row }">{{ row.selectedCount ?? 0 }} / {{ row.capacity ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button
              link
              type="primary"
              :loading="selectingId === row.id"
              :disabled="isClassFull(row)"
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

    <el-dialog v-model="extendVisible" title="延长修读申请" width="560px" destroy-on-close @closed="resetExtendForm">
      <el-alert
        class="extend-alert"
        type="info"
        :closable="false"
        show-icon
        title="延长申请经审批通过后，将同步更新学籍最长修读年限；同一时间只能存在一条待审批申请。"
      />
      <el-form ref="extendFormRef" :model="extendForm" :rules="extendRules" label-width="100px">
        <el-form-item label="项目名称">
          <span class="cell-title">{{ currentProgram?.programName || '-' }}</span>
        </el-form-item>
        <el-form-item label="延长至" prop="requestedEndDate">
          <el-date-picker
            v-model="extendForm.requestedEndDate"
            class="full"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择申请延长到的日期"
          />
        </el-form-item>
        <el-form-item label="申请理由" prop="reason">
          <el-input
            v-model="extendForm.reason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="说明未完成辅修课程的原因与后续修读计划"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="extendVisible = false">取消</el-button>
        <el-button type="primary" :loading="extending" @click="submitExtend">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  dropMinorSelection,
  fetchMinorProgress,
  fetchMyMinorPrograms,
  fetchMyMinorSelections,
  fetchSelectableMinorClasses,
  selectMinorCourse,
  submitMinorExtend
} from '@/api/minor'
import type {
  MinorApplyRow,
  MinorClassRow,
  MinorProgress,
  MinorSelectionRow
} from '@/api/minor'
import { formatDateTime } from '@/utils/teachingLabels'
import {
  assessTypeLabel,
  creditText,
  minorCourseStatus,
  minorProgramStatus,
  minorProgramType,
  minorSelectionStatus,
  termNoText
} from '@/utils/minorLabels'

defineOptions({ name: 'PortalMyMinorView' })

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const detailLoading = ref(false)
const programs = ref<MinorApplyRow[]>([])
const activeApplyId = ref('')
const progress = ref<MinorProgress | null>(null)
const selectableClasses = ref<MinorClassRow[]>([])
const mySelections = ref<MinorSelectionRow[]>([])

const currentProgram = computed(
  () => programs.value.find((item) => (item.applyId || item.id) === activeApplyId.value) ?? null
)

const currentSelections = computed(() => {
  const applyId = activeApplyId.value
  if (!applyId) return []
  return mySelections.value.filter((item) => !item.sourceApplyId || item.sourceApplyId === applyId)
})

function queryApplyId(): string {
  const raw = route.query.applyId
  return Array.isArray(raw) ? (raw[0] ?? '') : (raw ?? '')
}

// ---------------------------------------------------------------------------
// 数据加载
// ---------------------------------------------------------------------------

async function loadPrograms() {
  loading.value = true
  try {
    programs.value = await fetchMyMinorPrograms()
    const preferred = queryApplyId()
    const matched = programs.value.find((item) => (item.applyId || item.id) === preferred)
    const fallback = programs.value[0]
    activeApplyId.value = matched ? (matched.applyId || matched.id) : fallback ? fallback.applyId || fallback.id : ''
    if (activeApplyId.value) {
      await loadDetail(activeApplyId.value)
    }
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.value = false
  }
}

async function loadDetail(applyId: string) {
  if (!applyId) return
  detailLoading.value = true
  try {
    const [progressData, classes, selections] = await Promise.all([
      fetchMinorProgress(applyId),
      fetchSelectableMinorClasses(applyId),
      fetchMyMinorSelections()
    ])
    progress.value = progressData
    selectableClasses.value = classes
    mySelections.value = selections
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    detailLoading.value = false
  }
}

function handleTabChange() {
  progress.value = null
  selectableClasses.value = []
  mySelections.value = []
  void loadDetail(activeApplyId.value)
}

function progressPercent(data: MinorProgress | null): number {
  const rate = Number(data?.completionRate ?? 0)
  if (!Number.isFinite(rate)) return 0
  return Math.min(100, Math.max(0, Math.round(rate * 10) / 10))
}

function isClassFull(row: MinorClassRow): boolean {
  return Number(row.selectedCount ?? 0) >= Number(row.capacity ?? 0)
}

// ---------------------------------------------------------------------------
// 选课 / 退选
// ---------------------------------------------------------------------------

const selectVisible = ref(false)
const selectLoading = ref(false)
const selectingId = ref('')
const droppingId = ref('')

function openSelectDialog() {
  selectVisible.value = true
  selectLoading.value = true
  fetchSelectableMinorClasses(activeApplyId.value)
    .then((list) => {
      selectableClasses.value = list
    })
    .catch(() => {
      // 错误提示由 http 层统一处理
    })
    .finally(() => {
      selectLoading.value = false
    })
}

async function selectClass(row: MinorClassRow) {
  const applyId = activeApplyId.value
  if (!applyId) return
  selectingId.value = row.id
  try {
    await selectMinorCourse({ applyId, classId: row.id })
    ElMessage.success('选课成功')
    await loadDetail(applyId)
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    selectingId.value = ''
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

  droppingId.value = row.id
  try {
    await dropMinorSelection(row.id)
    ElMessage.success('已退选')
    await loadDetail(activeApplyId.value)
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    droppingId.value = ''
  }
}

// ---------------------------------------------------------------------------
// 延长申请
// ---------------------------------------------------------------------------

const extendVisible = ref(false)
const extending = ref(false)
const extendFormRef = ref<FormInstance>()
const extendForm = reactive({ requestedEndDate: '', reason: '' })

const extendRules: FormRules = {
  requestedEndDate: [{ required: true, message: '请选择申请延长到的日期', trigger: 'change' }],
  reason: [
    { required: true, message: '请填写申请理由', trigger: 'blur' },
    { max: 500, message: '申请理由不能超过 500 字', trigger: 'blur' }
  ]
}

function openExtendDialog() {
  extendForm.requestedEndDate = ''
  extendForm.reason = ''
  extendVisible.value = true
}

function resetExtendForm() {
  extendFormRef.value?.clearValidate()
}

async function submitExtend() {
  const valid = await extendFormRef.value?.validate().catch(() => false)
  if (!valid) return
  extending.value = true
  try {
    await submitMinorExtend({
      requestedEndDate: extendForm.requestedEndDate,
      reason: extendForm.reason.trim()
    })
    ElMessage.success('延长申请已提交，请等待审批')
    extendVisible.value = false
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    extending.value = false
  }
}

// ---------------------------------------------------------------------------
// 跳转
// ---------------------------------------------------------------------------

function goMinor() {
  void router.push('/portal/minor')
}

function goExtends() {
  void router.push('/portal/minor/extends')
}

onMounted(() => {
  void loadPrograms()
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

.program-overview {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 14px 16px;
  border-radius: 14px;
  background: linear-gradient(135deg, rgba(47, 107, 255, 0.06), rgba(20, 184, 212, 0.06));
}

.program-name-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.program-name {
  color: var(--jwc-ink);
  font-size: 17px;
  font-weight: 700;
}

.program-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 20px;
  margin-top: 8px;
  color: var(--jwc-text);
  font-size: 12px;
}

.program-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.course-table {
  margin-top: 14px;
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

.full {
  width: 100%;
}

.extend-alert {
  margin-bottom: 16px;
  border-radius: 12px;
}
</style>