<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">评教管理</h2>
        <p class="page-subtitle">维护评教任务、题目与覆盖教学班，跟踪评教进度并汇总结果；匿名评教不展示学生身份。</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openTaskDialog()">新建评教任务</el-button>
    </div>

    <el-tabs v-model="activeTab" class="eval-tabs" @tab-change="handleTabChange">
      <el-tab-pane label="任务管理" name="tasks">
        <el-card class="panel" shadow="never">
          <div class="filters">
            <el-radio-group v-model="status" class="status-tabs" @change="handleStatusChange">
              <el-radio-button v-for="option in statusOptions" :key="option.value" :value="option.value">
                {{ option.label }}
              </el-radio-button>
            </el-radio-group>
            <div class="filters-right">
              <el-select v-model="termId" placeholder="全部学期" class="term-filter" clearable @change="handleSearch">
                <el-option v-for="term in terms" :key="term.id" :label="termLabel(term)" :value="term.id" />
              </el-select>
              <el-button :icon="Refresh" @click="loadTasks">刷新</el-button>
            </div>
          </div>
        </el-card>

        <el-card class="panel" shadow="never">
          <el-table v-loading="loading" :data="tasks" stripe class="data-table" empty-text="暂无评教任务">
            <el-table-column label="任务名称" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">
                <div class="cell-title">{{ row.title }}</div>
                <div class="cell-sub">{{ evalTaskTypeLabel(row.taskType) }} · {{ row.termName || '—' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="评教时间" width="320">
              <template #default="{ row }">
                <div class="time-range">
                  {{ formatDateTimeText(row.startTime) }} ~ {{ formatDateTimeText(row.endTime) }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="匿名" width="76" align="center">
              <template #default="{ row }">
                <el-tag :type="Number(row.anonymous) === 1 ? 'success' : 'info'" effect="plain" size="small">
                  {{ Number(row.anonymous) === 1 ? '匿名' : '实名' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="教学班" prop="classCount" width="86" align="right" />
            <el-table-column label="评教记录" prop="recordCount" width="92" align="right" />
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="evalTaskStatusMeta(row.status).type" effect="light" size="small">
                  {{ evalTaskStatusMeta(row.status).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="330" align="center" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="openTaskDialog(row)">编辑</el-button>
                <el-button link type="primary" @click="openQuestions(row)">题目</el-button>
                <el-button link type="primary" @click="openClasses(row)">覆盖班级</el-button>
                <el-button v-if="row.status === 'DRAFT'" link type="success" @click="handlePublish(row)">发布</el-button>
                <el-button
                  v-if="row.status === 'PUBLISHED' || row.status === 'RUNNING'"
                  link
                  type="warning"
                  @click="handleClose(row)"
                >
                  关闭
                </el-button>
                <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="handleDelete(row)">删除</el-button>
                <el-button link type="info" @click="openResults(row)">结果</el-button>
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
              :page-sizes="[10, 20, 50]"
              @current-change="loadTasks"
              @size-change="handleSizeChange"
            />
          </div>
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="结果统计" name="results">
        <el-card class="panel" shadow="never">
          <div class="filters">
            <el-select
              v-model="resultsTaskId"
              placeholder="选择评教任务"
              class="task-filter"
              filterable
              @change="loadResults"
            >
              <el-option v-for="task in allTasks" :key="task.id" :label="task.title" :value="task.id" />
            </el-select>
            <div class="filters-right">
              <el-button :icon="Refresh" @click="loadTaskOptions(); loadResults()">刷新</el-button>
              <el-button :icon="Download" :disabled="!resultsTaskId" :loading="exporting" @click="handleExportResults">
                导出 CSV
              </el-button>
            </div>
          </div>
        </el-card>

        <template v-if="resultsTaskId">
          <div class="summary-grid">
            <div class="summary-item">
              <div class="label">覆盖教学班</div>
              <div class="value">{{ resultData?.items.length ?? 0 }}</div>
            </div>
            <div class="summary-item">
              <div class="label">参评记录</div>
              <div class="value">{{ totalRecords }}</div>
            </div>
            <div class="summary-item">
              <div class="label">应参评学生</div>
              <div class="value">{{ totalStudents }}</div>
            </div>
            <div class="summary-item">
              <div class="label">综合平均分</div>
              <div class="value">{{ formatScore(overallAvgScore) }}</div>
            </div>
            <div class="summary-item">
              <div class="label">整体参评率</div>
              <div class="value">{{ totalStudents ? formatPercent(totalRecords, totalStudents) : '—' }}</div>
            </div>
          </div>

          <el-card v-loading="resultsLoading" class="panel" shadow="never">
            <div class="panel-header">
              <div class="panel-title">教学班评教结果</div>
              <span class="muted">仅展示聚合结果，不包含学生身份信息</span>
            </div>
            <el-table :data="resultData?.items ?? []" stripe border empty-text="暂无评教结果">
              <el-table-column label="教学班" prop="classCode" width="130" />
              <el-table-column label="课程" prop="courseName" min-width="160" show-overflow-tooltip />
              <el-table-column label="教师" prop="teacherName" width="110" />
              <el-table-column label="应参评" prop="studentCount" width="86" align="right" />
              <el-table-column label="已参评" prop="recordCount" width="86" align="right" />
              <el-table-column label="参评率" width="96" align="right">
                <template #default="{ row }">{{ formatPercent(Number(row.recordCount), Number(row.studentCount)) }}</template>
              </el-table-column>
              <el-table-column label="平均分" width="100" align="right">
                <template #default="{ row }">{{ formatScore(row.avgScore) }}</template>
              </el-table-column>
            </el-table>
          </el-card>

          <div class="result-grid">
            <el-card class="panel" shadow="never">
              <div class="panel-header">
                <div class="panel-title">各教学班平均分</div>
              </div>
              <StatBars :items="classBars" />
            </el-card>
            <el-card class="panel" shadow="never">
              <div class="panel-header">
                <div class="panel-title">课堂教学优秀奖排名</div>
                <span class="muted">按平均分降序，仅统计已有评教记录的教师</span>
              </div>
              <el-table :data="awards" stripe border empty-text="暂无排名数据">
                <el-table-column label="排名" prop="rank" width="70" align="center" />
                <el-table-column label="教师" prop="teacherName" width="110" />
                <el-table-column label="参评人次" prop="recordCount" width="100" align="right" />
                <el-table-column label="平均分" width="100" align="right">
                  <template #default="{ row }">{{ formatScore(row.avgScore) }}</template>
                </el-table-column>
              </el-table>
            </el-card>
          </div>
        </template>
        <el-card v-else class="panel" shadow="never">
          <el-empty description="请选择评教任务查看结果统计" :image-size="96" />
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 任务编辑 -->
    <el-dialog v-model="taskDialogVisible" :title="editingId ? '编辑评教任务' : '新建评教任务'" width="620px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="学期" required>
          <el-select v-model="form.termId" placeholder="选择学期" class="form-control">
            <el-option v-for="term in terms" :key="term.id" :label="termLabel(term)" :value="term.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="任务类型" required>
          <el-select v-model="form.taskType" class="form-control">
            <el-option v-for="option in EVAL_TASK_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="任务名称" required>
          <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="如：2025-2026-1 学期期中评教" />
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-date-picker
            v-model="form.startTime"
            type="datetime"
            class="form-control"
            placeholder="选择开始时间"
            format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DD HH:mm:ss"
          />
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-date-picker
            v-model="form.endTime"
            type="datetime"
            class="form-control"
            placeholder="选择结束时间"
            format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DD HH:mm:ss"
          />
        </el-form-item>
        <el-form-item label="匿名评教">
          <el-switch v-model="form.anonymous" :active-value="1" :inactive-value="0" />
          <span class="muted form-hint">匿名时学生身份对教师与管理员均不可见</span>
        </el-form-item>
        <el-form-item label="任务说明">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="评教说明（选填）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="taskDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingTask" @click="handleSaveTask">保存</el-button>
      </template>
    </el-dialog>

    <!-- 题目维护 -->
    <el-drawer v-model="questionVisible" title="评教题目维护" size="820px" destroy-on-close>
      <div v-loading="questionLoading" class="drawer-body">
        <el-alert
          class="dialog-alert"
          type="info"
          show-icon
          :closable="false"
          title="评分题按满分折算；主观建议题不参与评分，建议设为非必答。"
        />
        <el-table :data="questionRows" border size="small" empty-text="暂无题目，请添加">
          <el-table-column label="序号" width="64" align="center">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="题目内容" min-width="240">
            <template #default="{ row }">
              <el-input v-model="row.questionText" size="small" placeholder="请输入题目" />
            </template>
          </el-table-column>
          <el-table-column label="题型" width="150">
            <template #default="{ row }">
              <el-select v-model="row.questionType" size="small" @change="handleQuestionTypeChange(row)">
                <el-option v-for="option in QUESTION_TYPE_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="满分" width="100">
            <template #default="{ row }">
              <el-input v-model="row.maxScore" size="small" :disabled="row.questionType === 'TEXT'" />
            </template>
          </el-table-column>
          <el-table-column label="必答" width="80" align="center">
            <template #default="{ row }">
              <el-switch
                v-model="row.required"
                :active-value="1"
                :inactive-value="0"
                :disabled="row.questionType === 'TEXT'"
              />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="70" align="center">
            <template #default="{ $index }">
              <el-button link type="danger" @click="removeQuestion($index)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="drawer-actions">
          <el-button type="primary" plain @click="addQuestion">+ 添加题目</el-button>
          <el-button type="primary" :loading="savingQuestions" @click="handleSaveQuestions">保存题目</el-button>
        </div>
      </div>
    </el-drawer>

    <!-- 覆盖教学班 -->
    <el-drawer v-model="classVisible" title="覆盖教学班" size="700px" destroy-on-close>
      <div v-loading="classLoading" class="drawer-body">
        <el-alert
          class="dialog-alert"
          type="info"
          show-icon
          :closable="false"
          title="发布后，所选教学班的学生可在评教时间内提交评价。"
        />
        <el-checkbox-group v-model="selectedClassIds" class="class-checkbox-group">
          <el-checkbox
            v-for="item in candidateClasses"
            :key="item.classId"
            :value="item.classId"
            class="class-checkbox"
          >
            <span class="class-label">{{ item.classCode }}</span>
            <span class="class-sub">{{ item.courseName }} · {{ item.className }}</span>
          </el-checkbox>
        </el-checkbox-group>
        <el-empty v-if="candidateClasses.length === 0" description="该学期暂无可选教学班" :image-size="80" />
        <div class="drawer-actions">
          <span class="muted">已选择 {{ selectedClassIds.length }} 个教学班</span>
          <el-button type="primary" :loading="savingClasses" @click="handleSaveClasses">保存覆盖范围</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, Plus, Refresh } from '@element-plus/icons-vue'
import StatBars from '@/components/grade/StatBars.vue'
import {
  closeEvalTask,
  createEvalTask,
  deleteEvalTask,
  exportEvalCsv,
  fetchEvalAwards,
  fetchEvalClasses,
  fetchEvalQuestions,
  fetchEvalResults,
  fetchEvalTasks,
  fetchGradeClasses,
  fetchGradeOptions,
  publishEvalTask,
  saveEvalClasses,
  saveEvalQuestions,
  updateEvalTask,
  type EvalAwardRow,
  type EvalClassRow,
  type EvalQuestionInput,
  type EvalResults,
  type EvalTaskRow,
  type EvalTaskSaveInput,
  type GradeClassRow,
  type GradeTermOption
} from '@/api/grades'
import {
  EVAL_TASK_TYPE_OPTIONS,
  QUESTION_TYPE_OPTIONS,
  evalTaskStatusMeta,
  evalTaskTypeLabel,
  formatDateTimeText,
  formatPercent,
  formatScore
} from '@/utils/gradeLabels'
import { exportFilename, saveBlob } from '@/utils/download'

const activeTab = ref('tasks')
const statusOptions = [
  { value: '', label: '全部' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'RUNNING', label: '进行中' },
  { value: 'CLOSED', label: '已关闭' }
]

const status = ref('')
const termId = ref('')
const terms = ref<GradeTermOption[]>([])
const tasks = ref<EvalTaskRow[]>([])
const allTasks = ref<EvalTaskRow[]>([])
const loading = ref(false)
const page = reactive({ pageNum: 1, pageSize: 10, total: 0 })

const taskDialogVisible = ref(false)
const editingId = ref('')
const savingTask = ref(false)
const form = reactive({
  termId: '',
  taskType: 'MIDTERM',
  title: '',
  startTime: '',
  endTime: '',
  anonymous: 1,
  description: ''
})

const questionVisible = ref(false)
const questionLoading = ref(false)
const savingQuestions = ref(false)
const questionTaskId = ref('')
const questionRows = ref<EvalQuestionInput[]>([])

const classVisible = ref(false)
const classLoading = ref(false)
const savingClasses = ref(false)
const classTaskId = ref('')
const candidateClasses = ref<GradeClassRow[]>([])
const selectedClassIds = ref<string[]>([])

const resultsTaskId = ref('')
const resultsLoading = ref(false)
const resultData = ref<EvalResults | null>(null)
const awards = ref<EvalAwardRow[]>([])
const exporting = ref(false)

const totalRecords = computed(() =>
  (resultData.value?.items ?? []).reduce((sum, item) => sum + (Number(item.recordCount) || 0), 0)
)

const totalStudents = computed(() =>
  (resultData.value?.items ?? []).reduce((sum, item) => sum + (Number(item.studentCount) || 0), 0)
)

const overallAvgScore = computed(() => {
  const items = resultData.value?.items ?? []
  let weighted = 0
  let count = 0
  for (const item of items) {
    const records = Number(item.recordCount) || 0
    const avg = Number(item.avgScore)
    if (records > 0 && !Number.isNaN(avg)) {
      weighted += avg * records
      count += records
    }
  }
  return count > 0 ? (weighted / count).toFixed(2) : null
})

const classBars = computed(() =>
  (resultData.value?.items ?? []).map((item) => ({
    label: item.classCode || item.courseName,
    value: Number(item.avgScore) || 0
  }))
)

function termLabel(term: GradeTermOption): string {
  return term.termCode || `${term.academicYear} 第 ${term.termNo} 学期`
}

async function initialize(): Promise<void> {
  try {
    const options = await fetchGradeOptions()
    terms.value = options.terms
    if (!form.termId) form.termId = options.terms[0]?.id || ''
  } catch {
    terms.value = []
  }
  await loadTasks()
  await loadTaskOptions()
}

async function loadTasks(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchEvalTasks({
      status: status.value || undefined,
      termId: termId.value || undefined,
      pageNum: page.pageNum,
      pageSize: page.pageSize
    })
    tasks.value = result.records
    page.total = Number(result.total) || 0
  } catch {
    tasks.value = []
    page.total = 0
  } finally {
    loading.value = false
  }
}

async function loadTaskOptions(): Promise<void> {
  try {
    const result = await fetchEvalTasks({ pageNum: 1, pageSize: 100 })
    allTasks.value = result.records
  } catch {
    allTasks.value = []
  }
}

async function handleStatusChange(): Promise<void> {
  page.pageNum = 1
  await loadTasks()
}

async function handleSearch(): Promise<void> {
  page.pageNum = 1
  await loadTasks()
}

function handleSizeChange(): void {
  page.pageNum = 1
  void loadTasks()
}

function handleTabChange(name: string | number): void {
  if (name === 'results') {
    void loadTaskOptions()
  }
}

function openTaskDialog(task?: EvalTaskRow): void {
  editingId.value = task?.id ?? ''
  form.termId = task?.termId || form.termId || terms.value[0]?.id || ''
  form.taskType = task?.taskType || 'MIDTERM'
  form.title = task?.title || ''
  form.startTime = (task?.startTime || '').replace('T', ' ').slice(0, 19)
  form.endTime = (task?.endTime || '').replace('T', ' ').slice(0, 19)
  form.anonymous = task ? Number(task.anonymous) : 1
  form.description = task?.description || ''
  taskDialogVisible.value = true
}

async function handleSaveTask(): Promise<void> {
  if (!form.termId) {
    ElMessage.warning('请选择学期')
    return
  }
  if (!form.title.trim()) {
    ElMessage.warning('请填写任务名称')
    return
  }
  if (!form.startTime || !form.endTime) {
    ElMessage.warning('请选择评教起止时间')
    return
  }
  if (form.startTime >= form.endTime) {
    ElMessage.warning('结束时间需晚于开始时间')
    return
  }
  const payload: EvalTaskSaveInput = {
    termId: Number(form.termId),
    taskType: form.taskType,
    title: form.title.trim(),
    startTime: form.startTime,
    endTime: form.endTime,
    anonymous: form.anonymous,
    description: form.description.trim() || null
  }
  savingTask.value = true
  try {
    if (editingId.value) {
      await updateEvalTask(editingId.value, payload)
      ElMessage.success('评教任务已更新')
    } else {
      await createEvalTask(payload)
      ElMessage.success('评教任务已创建，请继续维护题目与覆盖教学班后发布')
    }
    taskDialogVisible.value = false
    await Promise.all([loadTasks(), loadTaskOptions()])
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    savingTask.value = false
  }
}

async function handlePublish(task: EvalTaskRow): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `确认发布「${task.title}」吗？发布前请确认题目与覆盖教学班已维护完成。`,
      '发布评教任务',
      { type: 'warning', confirmButtonText: '确认发布', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await publishEvalTask(task.id)
    ElMessage.success('评教任务已发布')
    await loadTasks()
  } catch {
    // 错误信息已由 http 层提示。
  }
}

async function handleClose(task: EvalTaskRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认关闭「${task.title}」吗？关闭后学生将无法继续提交评教。`, '关闭评教任务', {
      type: 'warning',
      confirmButtonText: '确认关闭',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await closeEvalTask(task.id)
    ElMessage.success('评教任务已关闭')
    await loadTasks()
  } catch {
    // 错误信息已由 http 层提示。
  }
}

async function handleDelete(task: EvalTaskRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除草稿任务「${task.title}」吗？`, '删除评教任务', {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteEvalTask(task.id)
    ElMessage.success('评教任务已删除')
    await Promise.all([loadTasks(), loadTaskOptions()])
  } catch {
    // 错误信息已由 http 层提示。
  }
}

// ---------------------------------------------------------------------------
// 题目
// ---------------------------------------------------------------------------

async function openQuestions(task: EvalTaskRow): Promise<void> {
  questionVisible.value = true
  questionLoading.value = true
  questionTaskId.value = task.id
  questionRows.value = []
  try {
    const rows = await fetchEvalQuestions(task.id)
    questionRows.value = rows.map((item) => ({
      questionNo: Number(item.questionNo) || 1,
      questionText: item.questionText,
      questionType: item.questionType || 'RATING',
      maxScore: item.maxScore,
      sortNo: Number(item.sortNo) || 1,
      required: Number(item.required) || 0
    }))
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    questionLoading.value = false
  }
}

function addQuestion(): void {
  questionRows.value.push({
    questionNo: questionRows.value.length + 1,
    questionText: '',
    questionType: 'RATING',
    maxScore: '5',
    sortNo: questionRows.value.length + 1,
    required: 1
  })
}

function removeQuestion(index: number): void {
  questionRows.value.splice(index, 1)
}

function handleQuestionTypeChange(row: EvalQuestionInput): void {
  if (row.questionType === 'TEXT') {
    row.required = 0
    row.maxScore = '0'
  } else if (Number(row.maxScore) <= 0) {
    row.maxScore = row.questionType === 'RATING' ? '5' : '100'
  }
}

async function handleSaveQuestions(): Promise<void> {
  if (questionRows.value.length === 0) {
    ElMessage.warning('请至少添加一道题目')
    return
  }
  for (let index = 0; index < questionRows.value.length; index += 1) {
    const row = questionRows.value[index]
    if (!row.questionText.trim()) {
      ElMessage.warning(`第 ${index + 1} 题内容不能为空`)
      return
    }
    if (row.questionType !== 'TEXT') {
      const maxScore = Number(row.maxScore)
      if (Number.isNaN(maxScore) || maxScore <= 0) {
        ElMessage.warning(`第 ${index + 1} 题满分需大于 0`)
        return
      }
    }
  }
  savingQuestions.value = true
  try {
    await saveEvalQuestions(questionTaskId.value, questionRows.value)
    ElMessage.success('题目已保存')
    questionVisible.value = false
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    savingQuestions.value = false
  }
}

// ---------------------------------------------------------------------------
// 覆盖教学班
// ---------------------------------------------------------------------------

async function openClasses(task: EvalTaskRow): Promise<void> {
  classVisible.value = true
  classLoading.value = true
  classTaskId.value = task.id
  selectedClassIds.value = []
  candidateClasses.value = []
  try {
    const [existing, candidates] = await Promise.all([
      fetchEvalClasses(task.id),
      fetchGradeClasses(task.termId)
    ])
    candidateClasses.value = candidates
    const existingIds = new Set(existing.map((item: EvalClassRow) => String(item.classId)))
    selectedClassIds.value = candidates
      .filter((item) => existingIds.has(String(item.classId)))
      .map((item) => String(item.classId))
    // 已覆盖但当前学期教学班列表未包含的班（如教学班已归档）补充展示。
    const candidateIds = new Set(candidates.map((item) => String(item.classId)))
    for (const item of existing) {
      if (!candidateIds.has(String(item.classId))) {
        selectedClassIds.value.push(String(item.classId))
      }
    }
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    classLoading.value = false
  }
}

async function handleSaveClasses(): Promise<void> {
  savingClasses.value = true
  try {
    await saveEvalClasses(classTaskId.value, selectedClassIds.value)
    ElMessage.success('覆盖教学班已保存')
    classVisible.value = false
    await loadTasks()
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    savingClasses.value = false
  }
}

// ---------------------------------------------------------------------------
// 结果统计
// ---------------------------------------------------------------------------

function openResults(task: EvalTaskRow): void {
  activeTab.value = 'results'
  resultsTaskId.value = task.id
  void loadResults()
}

async function loadResults(): Promise<void> {
  if (!resultsTaskId.value) {
    resultData.value = null
    awards.value = []
    return
  }
  resultsLoading.value = true
  try {
    const [results, awardRows] = await Promise.all([
      fetchEvalResults({ taskId: resultsTaskId.value }),
      fetchEvalAwards(resultsTaskId.value)
    ])
    resultData.value = results
    awards.value = awardRows
  } catch {
    resultData.value = null
    awards.value = []
  } finally {
    resultsLoading.value = false
  }
}

async function handleExportResults(): Promise<void> {
  if (!resultsTaskId.value) return
  const task = allTasks.value.find((item) => item.id === resultsTaskId.value)
  exporting.value = true
  try {
    const blob = await exportEvalCsv(resultsTaskId.value)
    saveBlob(blob, exportFilename(`评教结果_${task?.title || resultsTaskId.value}`, 'csv'))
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
.panel {
  margin-bottom: 16px;
  border-radius: var(--jwc-radius);
  border: 1px solid var(--jwc-border);
  box-shadow: var(--jwc-shadow);
}

.eval-tabs {
  margin-top: -6px;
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

.task-filter {
  width: 340px;
}

.status-tabs :deep(.el-radio-button__inner) {
  border-radius: 10px;
  margin-right: 6px;
  border: 1px solid var(--jwc-border);
  box-shadow: none;
}

.data-table {
  width: 100%;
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

.time-range {
  color: var(--jwc-muted);
  font-size: 12px;
  white-space: nowrap;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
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

.result-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(340px, 1fr));
  gap: 16px;
}

.form-control {
  width: 100%;
}

.form-hint {
  margin-left: 12px;
}

.dialog-alert {
  margin-bottom: 14px;
}

.drawer-body {
  min-height: 160px;
}

.drawer-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 16px;
}

.class-checkbox-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.class-checkbox {
  height: auto;
  padding: 8px 10px;
  border: 1px solid var(--jwc-border);
  border-radius: 10px;
}

.class-label {
  color: var(--jwc-ink);
  font-weight: 600;
  margin-right: 10px;
}

.class-sub {
  color: var(--jwc-muted);
  font-size: 12px;
}
</style>