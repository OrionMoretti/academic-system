<template>
  <div class="entry-panel">
    <el-card class="panel" shadow="never">
      <div class="toolbar">
        <div class="toolbar-left">
          <div class="field">
            <span class="field-label">学期</span>
            <el-select
              v-model="termId"
              class="term-select"
              placeholder="选择学期"
              :loading="loadingOptions"
              @change="handleTermChange"
            >
              <el-option
                v-for="term in terms"
                :key="term.id"
                :label="termLabel(term)"
                :value="term.id"
              />
            </el-select>
          </div>
          <div class="field">
            <span class="field-label">教学班</span>
            <el-select
              v-model="classId"
              class="class-select"
              placeholder="选择教学班"
              filterable
              :loading="loadingClasses"
              @change="handleClassChange"
            >
              <el-option
                v-for="item in classes"
                :key="item.classId"
                :label="`${item.classCode} · ${item.courseName}`"
                :value="item.classId"
              />
            </el-select>
          </div>
        </div>
        <div class="toolbar-right">
          <el-button :icon="Refresh" :loading="loading" @click="handleRefresh">刷新</el-button>
          <el-button :icon="Setting" :disabled="!classId" @click="openConfig">考核方案</el-button>
        </div>
      </div>
    </el-card>

    <el-card v-if="!classId" class="panel" shadow="never">
      <el-empty description="当前学期暂无可录入的教学班" :image-size="96" />
    </el-card>

    <template v-else>
      <div class="class-summary">
        <div class="summary-cell">
          <span class="summary-label">教学班</span>
          <span class="summary-value">{{ activeClass?.classCode || '—' }}</span>
          <span class="summary-sub">{{ activeClass?.courseName || '—' }}</span>
        </div>
        <div class="summary-cell">
          <span class="summary-label">考核方式</span>
          <span class="summary-value">{{ scoreModeLabel(activeClass?.scoreMode) }}</span>
          <span class="summary-sub">{{ activeClass?.assessType || '—' }}</span>
        </div>
        <div class="summary-cell">
          <span class="summary-label">选课人数</span>
          <span class="summary-value">{{ roster?.students.length ?? activeClass?.selectedCount ?? 0 }}</span>
          <span class="summary-sub">学分 {{ activeClass?.credit || '—' }}</span>
        </div>
        <div class="summary-cell">
          <span class="summary-label">批次状态</span>
          <el-tag :type="batchMeta.type" effect="light" size="small">{{ batchMeta.label }}</el-tag>
          <span class="summary-sub">{{ statusSummary }}</span>
        </div>
      </div>

      <el-alert
        v-if="locked"
        class="lock-alert"
        type="warning"
        show-icon
        :closable="false"
        :title="`该教学班存在${batchMeta.label}的提交批次，成绩已锁定`"
        description="如需调整已发布成绩，请通过「成绩修改申请」流程处理。"
      />

      <el-alert
        v-if="isLevelMode"
        class="lock-alert"
        type="info"
        show-icon
        :closable="false"
        title="等级制课程不录入分项成绩"
        :description="
          gradeIdCount > 0
            ? '可在下方直接修改等级并保存；总评与绩点由教务审核时结算。'
            : '成绩记录将在整班提交时生成：如名单尚无成绩记录，请先保存分项或联系教务生成记录后再录入等级。'
        "
      />

      <el-card class="panel" shadow="never">
        <div class="component-bar">
          <div class="component-chips">
            <span class="component-title">考核构成</span>
            <el-tag
              v-for="comp in effectiveComponents"
              :key="comp.componentType"
              class="component-chip"
              effect="plain"
              round
            >
              {{ comp.componentName || componentTypeLabel(comp.componentType) }} · {{ trimScore(comp.weight, 2) }}%
            </el-tag>
            <span v-if="effectiveComponents.length === 0" class="muted">尚未配置考核方案</span>
          </div>
          <div class="component-hint">
            <span v-if="!isLevelMode">修改分项后请先「保存分项成绩」，再「计算总评」预览，最后「提交整班」。</span>
            <span v-else>等级成绩提交后进入审核流程。</span>
          </div>
        </div>

        <el-table
          v-loading="loading"
          :data="roster?.students ?? []"
          stripe
          border
          class="grade-table"
          empty-text="该教学班暂无学生名单"
        >
          <el-table-column label="学号" prop="studentNo" width="130" fixed />
          <el-table-column label="姓名" prop="studentName" width="100" fixed />
          <el-table-column
            v-for="comp in isLevelMode ? [] : effectiveComponents"
            :key="comp.componentType"
            :label="`${comp.componentName || componentTypeLabel(comp.componentType)}`"
            width="150"
            align="center"
          >
            <template #default="{ row }">
              <el-input-number
                v-model="scores[row.studentId][comp.componentType]"
                class="score-input"
                size="small"
                controls-position="right"
                :min="0"
                :max="Number(comp.fullScore) || 100"
                :precision="2"
                :step="1"
                :disabled="locked"
                @change="markDirty(comp.componentType)"
              />
            </template>
          </el-table-column>
          <el-table-column label="总评" width="96" align="right">
            <template #default="{ row }">
              <span class="score-text">{{ formatScore(previewOf(row).totalScore) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="绩点" width="86" align="right">
            <template #default="{ row }">
              <span class="score-text">{{ formatScore(previewOf(row).gradePoint) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="isLevelMode ? '等级（可编辑）' : '等级'" width="150" align="center">
            <template #default="{ row }">
              <el-select
                v-if="isLevelMode && row.gradeId"
                v-model="levelDraft[row.studentId]"
                size="small"
                placeholder="选择等级"
                :disabled="locked || row.status !== 'DRAFT'"
              >
                <el-option
                  v-for="option in levelOptions(roster?.scoreMode)"
                  :key="option.value"
                  :label="option.label"
                  :value="option.value"
                />
              </el-select>
              <span v-else>{{ isLevelMode ? levelLabel(levelDraft[row.studentId]) : levelLabel(row.levelResult) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="gradeStatusMeta(row.status).type" effect="light" size="small">
                {{ gradeStatusMeta(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="考试状态" width="96" align="center">
            <template #default="{ row }">
              <span :class="{ 'danger-text': row.examStatus && row.examStatus !== 'NORMAL' }">
                {{ examStatusLabel(row.examStatus) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="176" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">成绩明细</el-button>
              <el-button
                v-if="row.gradeId && !locked"
                link
                type="warning"
                @click="openExamDialog(row)"
              >
                考试状态
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="footer-bar">
          <div class="footer-hint">
            <template v-if="!isLevelMode">
              <span v-if="dirtyComponents.length > 0" class="dirty-text">
                {{ dirtyComponents.length }} 个分项有未保存修改
              </span>
              <span v-else class="muted">分项成绩已同步最近一次保存结果</span>
              <span v-if="hasPreview" class="muted"> · 总评为预览值，提交后正式落库</span>
            </template>
            <span v-else class="muted">等级修改需逐条保存</span>
          </div>
          <div class="footer-actions">
            <el-button
              v-if="!isLevelMode"
              type="primary"
              plain
              :loading="saving"
              :disabled="locked || dirtyComponents.length === 0"
              @click="handleSaveComponents"
            >
              保存分项成绩
            </el-button>
            <el-button v-else type="primary" plain :loading="saving" :disabled="locked || !canSaveLevel" @click="handleSaveLevels">
              保存等级
            </el-button>
            <el-button v-if="!isLevelMode" :loading="calculating" :disabled="locked" @click="handleCalculate">
              计算总评
            </el-button>
            <el-button type="primary" :loading="submitting" :disabled="locked" @click="handleSubmitClass">
              提交整班
            </el-button>
          </div>
        </div>
      </el-card>
    </template>

    <!-- 考核方案 -->
    <el-dialog v-model="configDialogVisible" title="考核方案配置" width="760px" destroy-on-close>
      <el-alert
        class="dialog-alert"
        type="info"
        show-icon
        :closable="false"
        title="各分项权重之和必须等于 100%，满分用于限制分项录入上限。"
      />
      <el-table :data="configDraft" border size="small">
        <el-table-column label="分项类型" width="150">
          <template #default="{ row }">
            <el-select v-model="row.componentType" size="small" @change="handleConfigTypeChange(row)">
              <el-option v-for="option in COMPONENT_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="显示名称" min-width="150">
          <template #default="{ row }">
            <el-input v-model="row.componentName" size="small" placeholder="如：平时成绩" />
          </template>
        </el-table-column>
        <el-table-column label="权重(%)" width="120">
          <template #default="{ row }">
            <el-input v-model="row.weight" size="small" placeholder="0" />
          </template>
        </el-table-column>
        <el-table-column label="满分" width="120">
          <template #default="{ row }">
            <el-input v-model="row.fullScore" size="small" placeholder="100" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeConfigRow($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="config-footer">
        <el-button text type="primary" @click="addConfigRow">+ 添加分项</el-button>
        <span :class="weightSum === 100 ? 'muted' : 'danger-text'">权重合计：{{ weightSum }}%</span>
      </div>
      <template #footer>
        <el-button @click="configDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingConfig" @click="handleSaveConfig">保存方案</el-button>
      </template>
    </el-dialog>

    <!-- 成绩明细 -->
    <el-dialog v-model="detailVisible" title="成绩明细" width="680px" destroy-on-close>
      <template v-if="detailRow">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="学号">{{ detailRow.studentNo }}</el-descriptions-item>
          <el-descriptions-item label="姓名">{{ detailRow.studentName }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ gradeStatusMeta(detailRow.status).label }}</el-descriptions-item>
          <el-descriptions-item label="考试状态">{{ examStatusLabel(detailRow.examStatus) }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="detailComponents" border size="small" class="detail-table">
          <el-table-column label="分项" prop="componentName" />
          <el-table-column label="权重" width="100" align="right">
            <template #default="{ row }">{{ trimScore(row.weight, 2) }}%</template>
          </el-table-column>
          <el-table-column label="满分" width="100" align="right">
            <template #default="{ row }">{{ trimScore(row.fullScore, 2) }}</template>
          </el-table-column>
          <el-table-column label="得分" width="120" align="right">
            <template #default="{ row }">{{ formatScore(row.score) }}</template>
          </el-table-column>
        </el-table>
        <el-descriptions class="detail-table" :column="3" border size="small">
          <el-descriptions-item label="总评（预览）">{{ formatScore(previewOf(detailRow).totalScore) }}</el-descriptions-item>
          <el-descriptions-item label="绩点">{{ formatScore(previewOf(detailRow).gradePoint) }}</el-descriptions-item>
          <el-descriptions-item label="是否通过">{{ passText(previewOf(detailRow).isPass) }}</el-descriptions-item>
        </el-descriptions>
        <el-alert
          v-if="previewOf(detailRow).error"
          class="dialog-alert"
          type="error"
          show-icon
          :closable="false"
          :title="String(previewOf(detailRow).error)"
        />
      </template>
    </el-dialog>

    <!-- 考试状态 -->
    <el-dialog v-model="examDialog.visible" title="变更考试状态" width="480px" destroy-on-close>
      <el-form label-width="96px">
        <el-form-item label="学生">
          <span>{{ examDialog.row?.studentName || '—' }}</span>
        </el-form-item>
        <el-form-item label="考试状态">
          <el-select v-model="examDialog.examStatus" placeholder="选择考试状态">
            <el-option v-for="option in EXAM_STATUS_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="期中旷考">
          <el-switch v-model="examDialog.midtermAbsent" :active-value="1" :inactive-value="0" />
          <span class="muted switch-hint">开启后总评按 90% 折算</span>
        </el-form-item>
        <el-form-item label="变更原因">
          <el-input v-model="examDialog.reason" type="textarea" :rows="3" placeholder="请填写变更依据（选填）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="examDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="savingExam" @click="handleSaveExamStatus">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Setting } from '@element-plus/icons-vue'
import {
  calculateGrades,
  fetchAssessConfig,
  fetchGradeClasses,
  fetchGradeComponentScores,
  fetchGradeOptions,
  fetchGradeStudents,
  markExamStatus,
  saveAssessConfig,
  saveGradeComponentScores,
  submitClassGrades,
  updateGradeRecord,
  type AssessComponent,
  type AssessConfig,
  type GradeClassRow,
  type GradeRoster,
  type GradeStudentRow,
  type GradeTermOption
} from '@/api/grades'
import {
  COMPONENT_OPTIONS,
  EXAM_STATUS_OPTIONS,
  batchStatusMeta,
  componentTypeLabel,
  examStatusLabel,
  formatScore,
  gradeStatusMeta,
  levelLabel,
  levelOptions,
  passText,
  scoreModeLabel,
  trimScore
} from '@/utils/gradeLabels'

const props = withDefaults(defineProps<{ mode?: 'admin' | 'teacher' }>(), { mode: 'admin' })

interface PreviewInfo {
  totalScore: string | null
  gradePoint: string | null
  isPass: boolean | number | null
  error?: string | null
}

type ScoreMap = Record<string, Record<string, number | null>>

const loadingOptions = ref(false)
const loadingClasses = ref(false)
const loading = ref(false)
const saving = ref(false)
const calculating = ref(false)
const submitting = ref(false)
const savingConfig = ref(false)
const savingExam = ref(false)

const terms = ref<GradeTermOption[]>([])
const termId = ref('')
const classes = ref<GradeClassRow[]>([])
const classId = ref('')
const roster = ref<GradeRoster | null>(null)
const config = ref<AssessConfig | null>(null)
const scores = ref<ScoreMap>({})
const levelDraft = ref<Record<string, string>>({})
const previews = ref<Record<string, PreviewInfo>>({})
const dirtyComponents = ref<string[]>([])

const activeClass = computed<GradeClassRow | null>(
  () => classes.value.find((item) => item.classId === classId.value) ?? null
)

const batchMeta = computed(() => batchStatusMeta(activeClass.value?.batchStatus))

const locked = computed(() =>
  ['SUBMITTED', 'DEPT_APPROVED', 'ACADEMIC_APPROVED'].includes(activeClass.value?.batchStatus ?? '')
)

const isLevelMode = computed(
  () => roster.value?.scoreMode === 'FIVE_LEVEL' || roster.value?.scoreMode === 'TWO_LEVEL'
)

const effectiveComponents = computed(() =>
  [...(config.value?.components ?? [])].sort((a, b) => Number(a.sortNo) - Number(b.sortNo))
)

const gradeIdCount = computed(
  () => (roster.value?.students ?? []).filter((student) => Boolean(student.gradeId)).length
)

const hasPreview = computed(() => Object.keys(previews.value).length > 0)

const canSaveLevel = computed(() =>
  (roster.value?.students ?? []).some((student) => {
    if (!student.gradeId) return false
    return (levelDraft.value[student.studentId] ?? '') !== (student.levelResult ?? '')
  })
)

const statusSummary = computed(() => {
  if (!activeClass.value) return ''
  if (locked.value) return '成绩编辑已锁定'
  if (activeClass.value.batchStatus === 'REJECTED') return '上次批次被驳回，可修改后重新提交'
  return '成绩尚未提交'
})

function termLabel(term: GradeTermOption): string {
  return term.termCode || `${term.academicYear} 第 ${term.termNo} 学期`
}

function toNumberOrNull(value: string | number | null | undefined): number | null {
  if (value === null || value === undefined || value === '') return null
  const num = Number(value)
  return Number.isNaN(num) ? null : num
}

function legacyScore(student: GradeStudentRow, componentType: string): number | null {
  switch (componentType) {
    case 'USUAL':
      return toNumberOrNull(student.usualScore)
    case 'MIDTERM':
      return toNumberOrNull(student.midtermScore)
    case 'EXPERIMENT':
      return toNumberOrNull(student.experimentScore)
    case 'FINAL':
      return toNumberOrNull(student.finalScore)
    default:
      return null
  }
}

function previewOf(row: GradeStudentRow): PreviewInfo {
  return (
    previews.value[row.studentId] ?? {
      totalScore: row.totalScore,
      gradePoint: row.gradePoint,
      isPass: row.isPass,
      error: null
    }
  )
}

async function initialize(): Promise<void> {
  loadingOptions.value = true
  try {
    const options = await fetchGradeOptions()
    terms.value = options.terms
    classes.value = options.classes
    termId.value = options.classes[0]?.termId || options.terms[0]?.id || ''
    classId.value = options.classes[0]?.classId || ''
  } catch {
    terms.value = []
    classes.value = []
  } finally {
    loadingOptions.value = false
  }
  if (classId.value) await loadClass()
}

async function handleTermChange(): Promise<void> {
  classId.value = ''
  roster.value = null
  config.value = null
  scores.value = {}
  previews.value = {}
  loadingClasses.value = true
  try {
    classes.value = await fetchGradeClasses(termId.value)
    classId.value = classes.value[0]?.classId || ''
  } catch {
    classes.value = []
  } finally {
    loadingClasses.value = false
  }
  if (classId.value) await loadClass()
}

async function handleClassChange(): Promise<void> {
  await loadClass()
}

async function refreshClasses(): Promise<void> {
  if (!termId.value) return
  try {
    classes.value = await fetchGradeClasses(termId.value)
  } catch {
    // 列表刷新失败由 http 层提示，保留旧数据。
  }
}

async function loadClass(): Promise<void> {
  if (!classId.value) return
  const currentClassId = classId.value
  loading.value = true
  dirtyComponents.value = []
  try {
    const [rosterData, configData, componentRows] = await Promise.all([
      fetchGradeStudents(currentClassId),
      fetchAssessConfig(currentClassId),
      fetchGradeComponentScores(currentClassId)
    ])
    if (currentClassId !== classId.value) return
    roster.value = rosterData
    config.value = configData
    const scoreMap: ScoreMap = {}
    const levels: Record<string, string> = {}
    for (const student of rosterData.students) {
      const row: Record<string, number | null> = {}
      for (const component of configData.components) {
        const matched = componentRows.find(
          (item) =>
            String(item.studentId) === String(student.studentId) &&
            item.componentType === component.componentType
        )
        row[component.componentType] =
          matched !== undefined ? toNumberOrNull(matched.score) : legacyScore(student, component.componentType)
      }
      scoreMap[student.studentId] = row
      levels[student.studentId] = student.levelResult ?? ''
    }
    scores.value = scoreMap
    levelDraft.value = levels
    previews.value = {}
  } catch {
    roster.value = null
    config.value = null
  } finally {
    loading.value = false
  }
}

async function handleRefresh(): Promise<void> {
  await refreshClasses()
  await loadClass()
}

function markDirty(componentType: string): void {
  if (!dirtyComponents.value.includes(componentType)) {
    dirtyComponents.value.push(componentType)
  }
}

async function handleSaveComponents(): Promise<void> {
  if (!roster.value || !classId.value) return
  if (dirtyComponents.value.length === 0) {
    ElMessage.info('没有需要保存的分项修改')
    return
  }
  saving.value = true
  try {
    for (const componentType of [...dirtyComponents.value]) {
      const items = roster.value.students.map((student) => ({
        studentId: student.studentId,
        score: scores.value[student.studentId]?.[componentType] ?? null
      }))
      const count = await saveGradeComponentScores(classId.value, componentType, items)
      ElMessage.success(`${componentTypeLabel(componentType)}已保存 ${count} 条`)
    }
    dirtyComponents.value = []
    await loadClass()
  } catch {
    // 错误信息已由 http 拦截器提示。
  } finally {
    saving.value = false
  }
}

async function handleCalculate(): Promise<void> {
  if (!classId.value) return
  calculating.value = true
  try {
    const result = await calculateGrades(classId.value)
    const map: Record<string, PreviewInfo> = {}
    for (const student of result.students) {
      map[student.studentId] = {
        totalScore: student.totalScore ?? null,
        gradePoint: student.gradePoint ?? null,
        isPass: student.isPass ?? null,
        error: student.error ?? null
      }
    }
    previews.value = map
    const errorCount = result.students.filter((student) => student.error).length
    if (errorCount > 0) {
      ElMessage.warning(`总评已计算，${errorCount} 名学生存在异常，请查看成绩明细`)
    } else {
      ElMessage.success('总评计算完成，确认无误后请提交整班')
    }
  } catch {
    // 错误信息已由 http 拦截器提示。
  } finally {
    calculating.value = false
  }
}

async function handleSubmitClass(): Promise<void> {
  if (!roster.value || !classId.value || locked.value) return
  try {
    await ElMessageBox.confirm(
      `即将提交「${roster.value.className} · ${roster.value.courseName}」共 ${roster.value.students.length} 名学生的成绩，提交后进入系部初审。`,
      '提交整班成绩',
      { type: 'warning', confirmButtonText: '确认提交', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  submitting.value = true
  try {
    const batchId = await submitClassGrades(classId.value)
    ElMessage.success(`提交成功，批次号：${batchId}`)
    await refreshClasses()
    await loadClass()
  } catch {
    // 错误信息已由 http 拦截器提示。
  } finally {
    submitting.value = false
  }
}

async function handleSaveLevels(): Promise<void> {
  if (!roster.value) return
  saving.value = true
  let count = 0
  try {
    for (const student of roster.value.students) {
      if (!student.gradeId) continue
      const next = levelDraft.value[student.studentId] ?? ''
      if (!next || next === (student.levelResult ?? '')) continue
      await updateGradeRecord(student.gradeId, { levelResult: next })
      count += 1
    }
    ElMessage.success(`已保存 ${count} 名学生的等级成绩`)
    await loadClass()
  } catch {
    // 错误信息已由 http 拦截器提示。
  } finally {
    saving.value = false
  }
}

// ---------------------------------------------------------------------------
// 考核方案
// ---------------------------------------------------------------------------

const configDialogVisible = ref(false)
const configDraft = ref<AssessComponent[]>([])

const weightSum = computed(() =>
  configDraft.value.reduce((sum, item) => sum + (Number(item.weight) || 0), 0)
)

function openConfig(): void {
  if (!config.value) return
  configDraft.value = config.value.components.map((item) => ({ ...item }))
  configDialogVisible.value = true
}

function handleConfigTypeChange(item: AssessComponent): void {
  item.componentName = componentTypeLabel(item.componentType)
}

function addConfigRow(): void {
  const used = new Set(configDraft.value.map((item) => item.componentType))
  const next = COMPONENT_OPTIONS.find((option) => !used.has(option.value))
  if (!next) {
    ElMessage.warning('考核分项已覆盖全部类型')
    return
  }
  configDraft.value.push({
    componentType: next.value,
    componentName: next.label,
    weight: '0',
    fullScore: '100',
    sortNo: configDraft.value.length + 1
  })
}

function removeConfigRow(index: number): void {
  configDraft.value.splice(index, 1)
}

async function handleSaveConfig(): Promise<void> {
  if (!classId.value) return
  if (configDraft.value.length === 0) {
    ElMessage.warning('请至少配置一个考核分项')
    return
  }
  const types = new Set<string>()
  for (const item of configDraft.value) {
    if (types.has(item.componentType)) {
      ElMessage.warning('考核分项类型不能重复')
      return
    }
    types.add(item.componentType)
    if (!item.componentName.trim()) {
      ElMessage.warning('请填写分项显示名称')
      return
    }
    const weight = Number(item.weight)
    const fullScore = Number(item.fullScore)
    if (Number.isNaN(weight) || weight < 0 || weight > 100) {
      ElMessage.warning(`${item.componentName}的权重需在 0-100 之间`)
      return
    }
    if (Number.isNaN(fullScore) || fullScore <= 0) {
      ElMessage.warning(`${item.componentName}的满分需大于 0`)
      return
    }
  }
  if (weightSum.value !== 100) {
    ElMessage.warning(`各分项权重之和必须为 100%，当前为 ${weightSum.value}%`)
    return
  }
  savingConfig.value = true
  try {
    await saveAssessConfig(classId.value, configDraft.value)
    ElMessage.success('考核方案已保存')
    configDialogVisible.value = false
    await loadClass()
  } catch {
    // 错误信息已由 http 拦截器提示。
  } finally {
    savingConfig.value = false
  }
}

// ---------------------------------------------------------------------------
// 明细 / 考试状态
// ---------------------------------------------------------------------------

const detailVisible = ref(false)
const detailRow = ref<GradeStudentRow | null>(null)

const detailComponents = computed(() => {
  const row = detailRow.value
  if (!row) return []
  return effectiveComponents.value.map((component) => ({
    componentName: component.componentName || componentTypeLabel(component.componentType),
    weight: component.weight,
    fullScore: component.fullScore,
    score: scores.value[row.studentId]?.[component.componentType] ?? null
  }))
})

function openDetail(row: GradeStudentRow): void {
  detailRow.value = row
  detailVisible.value = true
}

const examDialog = reactive({
  visible: false,
  row: null as GradeStudentRow | null,
  examStatus: 'NORMAL',
  midtermAbsent: 0,
  reason: ''
})

function openExamDialog(row: GradeStudentRow): void {
  examDialog.row = row
  examDialog.examStatus = row.examStatus || 'NORMAL'
  examDialog.midtermAbsent = row.midtermAbsent ?? 0
  examDialog.reason = ''
  examDialog.visible = true
}

async function handleSaveExamStatus(): Promise<void> {
  const row = examDialog.row
  if (!row?.gradeId) return
  savingExam.value = true
  try {
    await markExamStatus(row.gradeId, {
      examStatus: examDialog.examStatus,
      midtermAbsent: examDialog.midtermAbsent,
      reason: examDialog.reason || undefined
    })
    ElMessage.success('考试状态已更新')
    examDialog.visible = false
    await loadClass()
  } catch {
    // 错误信息已由 http 拦截器提示。
  } finally {
    savingExam.value = false
  }
}

onMounted(initialize)
</script>

<style scoped>
.entry-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel {
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.toolbar-left {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
}

.toolbar-right {
  display: flex;
  gap: 10px;
}

.field {
  display: flex;
  align-items: center;
  gap: 8px;
}

.field-label {
  color: var(--jwc-muted);
  font-size: 13px;
  white-space: nowrap;
}

.term-select {
  width: 210px;
}

.class-select {
  width: 340px;
}

.class-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 14px;
}

.summary-cell {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 18px 20px;
  border: 1px solid var(--jwc-border);
  border-radius: 16px;
  background: linear-gradient(145deg, #ffffff 0%, #f7faff 100%);
  box-shadow: 0 12px 30px rgba(20, 33, 61, 0.05);
}

.summary-label {
  color: var(--jwc-muted);
  font-size: 12px;
  letter-spacing: 1px;
}

.summary-value {
  color: var(--jwc-ink);
  font-size: 20px;
  font-weight: 700;
}

.summary-sub {
  color: var(--jwc-muted);
  font-size: 12px;
}

.lock-alert {
  margin: 0;
}

.component-bar {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.component-chips {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.component-title {
  color: var(--jwc-ink);
  font-size: 13px;
  font-weight: 600;
}

.component-chip {
  border-color: rgba(47, 107, 255, 0.24);
  color: var(--jwc-brand-deep);
  background: rgba(47, 107, 255, 0.06);
}

.component-hint {
  color: var(--jwc-muted);
  font-size: 12px;
  line-height: 1.6;
}

.grade-table {
  border-radius: 14px;
  overflow: hidden;
}

.score-input {
  width: 118px;
}

.score-text {
  font-variant-numeric: tabular-nums;
  font-weight: 600;
  color: var(--jwc-ink);
}

.danger-text {
  color: #d14343;
}

.footer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-top: 16px;
}

.footer-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.dirty-text {
  color: #b7791f;
  font-size: 13px;
}

.footer-hint {
  font-size: 13px;
}

.dialog-alert {
  margin-bottom: 14px;
}

.detail-table {
  margin-top: 16px;
}

.config-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
}

.switch-hint {
  margin-left: 10px;
}
</style>