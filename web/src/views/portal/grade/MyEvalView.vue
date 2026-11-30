<template>
  <div class="page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">我的评教</h2>
        <p class="page-subtitle">对已选课程的教学情况进行匿名评价；评价提交后不可修改，教师仅能看到聚合结果。</p>
      </div>
      <el-button :icon="Refresh" @click="loadTasks">刷新</el-button>
    </div>

    <div class="summary-grid">
      <div class="summary-item">
        <div class="label">待评教学班</div>
        <div class="value primary">{{ pendingTasks.length }}</div>
      </div>
      <div class="summary-item">
        <div class="label">已评教学班</div>
        <div class="value">{{ evaluatedTasks.length }}</div>
      </div>
      <div class="summary-item">
        <div class="label">评教任务总数</div>
        <div class="value">{{ tasks.length }}</div>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-radio-group v-model="filterStatus" class="status-tabs">
          <el-radio-button value="ALL">全部</el-radio-button>
          <el-radio-button value="PENDING">待评教</el-radio-button>
          <el-radio-button value="EVALUATED">已评教</el-radio-button>
        </el-radio-group>
      </div>
    </el-card>

    <el-card class="panel" shadow="never">
      <el-table v-loading="loading" :data="displayTasks" stripe class="data-table" empty-text="暂无需评教的教学班">
        <el-table-column label="评教任务" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="cell-title">{{ row.title }}</div>
            <div class="cell-sub">{{ evalTaskTypeLabel(row.taskType) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="教学班" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="cell-title">{{ row.courseName }}</div>
            <div class="cell-sub">{{ row.classCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="任课教师" prop="teacherName" width="120" />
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
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="evalClassStatusMeta(row.status).type" effect="light" size="small">
              {{ evalClassStatusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" align="center" fixed="right">
          <template #default="{ row }">
            <el-button v-if="isEvaluated(row)" link type="info" @click="openEvaluated(row)">查看评价</el-button>
            <el-button v-else link type="primary" @click="openEvaluate(row)">去评教</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 评教表单 -->
    <el-dialog
      v-model="evaluateVisible"
      :title="isEvaluated(currentTask) ? '评教记录' : '课程评教'"
      width="760px"
      destroy-on-close
      :close-on-click-modal="false"
    >
      <div v-loading="formLoading" class="eval-dialog-body">
        <template v-if="formData">
          <el-descriptions :column="2" border class="eval-meta">
            <el-descriptions-item label="评教任务">{{ formData.task.title }}</el-descriptions-item>
            <el-descriptions-item label="任课教师">{{ formData.taskClass.teacherName || currentTask?.teacherName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="教学班">
              {{ formData.taskClass.classCode }} · {{ formData.taskClass.courseName }}
            </el-descriptions-item>
            <el-descriptions-item label="评教方式">
              {{ Number(formData.task.anonymous) === 1 ? '匿名评教' : '实名评教' }}
            </el-descriptions-item>
          </el-descriptions>

          <template v-if="!isEvaluated(currentTask) && !formData.myRecord">
            <el-form label-position="top" class="eval-form">
              <el-form-item
                v-for="(question, index) in formData.questions"
                :key="question.id || index"
                :required="Number(question.required) === 1"
              >
                <template #label>
                  <span class="question-label">
                    {{ index + 1 }}. {{ question.questionText }}
                    <el-tag size="small" effect="plain" type="info">{{ questionTypeLabel(question.questionType) }}</el-tag>
                  </span>
                </template>

                <el-rate
                  v-if="question.questionType === 'RATING'"
                  v-model="scoreDrafts[index]"
                  :max="ratingMax(question)"
                  show-score
                  :texts="ratingTexts"
                />
                <el-input-number
                  v-else-if="question.questionType === 'SCORE'"
                  v-model="scoreDrafts[index]"
                  :min="0"
                  :max="Number(question.maxScore) || 100"
                  :step="1"
                  controls-position="right"
                />
                <template v-else-if="question.questionType === 'SINGLE'">
                  <el-radio-group v-if="Number(question.maxScore) <= 10" v-model="scoreDrafts[index]">
                    <el-radio v-for="score in singleOptions(question)" :key="score" :value="score">
                      {{ score }} 分
                    </el-radio>
                  </el-radio-group>
                  <el-input-number
                    v-else
                    v-model="scoreDrafts[index]"
                    :min="0"
                    :max="Number(question.maxScore) || 100"
                    controls-position="right"
                  />
                </template>
                <el-input
                  v-else
                  v-model="textDrafts[index]"
                  type="textarea"
                  :rows="3"
                  maxlength="500"
                  show-word-limit
                  placeholder="请输入你的意见或建议"
                />
                <div v-if="question.questionType !== 'TEXT'" class="question-hint">
                  满分 {{ formatScore(question.maxScore) }} 分
                </div>
              </el-form-item>

              <el-form-item label="总体评价（选填）">
                <el-input
                  v-model="commentDraft"
                  type="textarea"
                  :rows="3"
                  maxlength="300"
                  show-word-limit
                  placeholder="可填写对课程与教师的整体建议"
                />
              </el-form-item>
            </el-form>
          </template>

          <template v-else>
            <el-alert
              type="success"
              show-icon
              :closable="false"
              title="该教学班评教已提交"
              description="评价内容已匿名归档，提交后不可修改。"
              class="submitted-alert"
            />
            <el-descriptions v-if="formData.myRecord" :column="2" border>
              <el-descriptions-item label="评价总分">
                {{ formatScore(formData.myRecord.totalScore) }}
              </el-descriptions-item>
              <el-descriptions-item label="提交时间">
                {{ formatDateTimeText(formData.myRecord.submitTime) }}
              </el-descriptions-item>
              <el-descriptions-item label="评价状态">{{ formData.myRecord.status || '已提交' }}</el-descriptions-item>
              <el-descriptions-item label="总体评价">{{ formData.myRecord.comment || '—' }}</el-descriptions-item>
            </el-descriptions>
            <el-empty v-else description="暂未查询到评价记录" :image-size="80" />
          </template>
        </template>
        <el-empty v-else-if="!formLoading" description="评教表单加载失败或任务已关闭" :image-size="96" />
      </div>
      <template #footer>
        <el-button @click="evaluateVisible = false">关闭</el-button>
        <el-button
          v-if="formData && !isEvaluated(currentTask) && !formData.myRecord"
          type="primary"
          :loading="submitting"
          @click="handleSubmit"
        >
          提交评教
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import {
  fetchEvalForm,
  fetchMyEvalTasks,
  submitEval,
  type EvalForm,
  type EvalMyTaskRow,
  type EvalQuestionRow
} from '@/api/grades'
import {
  evalClassStatusMeta,
  evalTaskTypeLabel,
  formatDateTimeText,
  formatScore,
  questionTypeLabel
} from '@/utils/gradeLabels'

const tasks = ref<EvalMyTaskRow[]>([])
const loading = ref(false)
const filterStatus = ref<'ALL' | 'PENDING' | 'EVALUATED'>('ALL')

const evaluateVisible = ref(false)
const formLoading = ref(false)
const submitting = ref(false)
const formData = ref<EvalForm | null>(null)
const currentTask = ref<EvalMyTaskRow | null>(null)
const scoreDrafts = ref<Record<number, number>>({})
const textDrafts = ref<Record<number, string>>({})
const commentDraft = ref('')

const ratingTexts = ['非常不满意', '不满意', '基本满意', '满意', '非常满意']

function isEvaluated(task: EvalMyTaskRow | null): boolean {
  if (!task) return false
  return Number(task.submitted) === 1 || task.status === 'EVALUATED'
}

const pendingTasks = computed(() => tasks.value.filter((task) => !isEvaluated(task)))
const evaluatedTasks = computed(() => tasks.value.filter((task) => isEvaluated(task)))

const displayTasks = computed(() => {
  if (filterStatus.value === 'PENDING') return pendingTasks.value
  if (filterStatus.value === 'EVALUATED') return evaluatedTasks.value
  return tasks.value
})

function ratingMax(question: EvalQuestionRow): number {
  return Math.max(1, Number(question.maxScore) || 5)
}

function singleOptions(question: EvalQuestionRow): number[] {
  const max = Math.max(1, Math.floor(Number(question.maxScore) || 5))
  return Array.from({ length: max }, (_, index) => index + 1)
}

async function loadTasks(): Promise<void> {
  loading.value = true
  try {
    tasks.value = await fetchMyEvalTasks()
  } catch {
    tasks.value = []
  } finally {
    loading.value = false
  }
}

async function openEvaluate(task: EvalMyTaskRow): Promise<void> {
  currentTask.value = task
  evaluateVisible.value = true
  formLoading.value = true
  formData.value = null
  scoreDrafts.value = {}
  textDrafts.value = {}
  commentDraft.value = ''
  try {
    const form = await fetchEvalForm(task.taskClassId)
    formData.value = form
    for (let index = 0; index < form.questions.length; index += 1) {
      scoreDrafts.value[index] = 0
      textDrafts.value[index] = ''
    }
  } catch {
    formData.value = null
  } finally {
    formLoading.value = false
  }
}

async function openEvaluated(task: EvalMyTaskRow): Promise<void> {
  currentTask.value = task
  evaluateVisible.value = true
  formLoading.value = true
  formData.value = null
  try {
    formData.value = await fetchEvalForm(task.taskClassId)
  } catch {
    formData.value = null
  } finally {
    formLoading.value = false
  }
}

async function handleSubmit(): Promise<void> {
  const form = formData.value
  if (!form || !currentTask.value) return
  const answers: { questionId: number; score?: number; answerText?: string }[] = []
  for (let index = 0; index < form.questions.length; index += 1) {
    const question = form.questions[index]
    const questionId = Number(question.id)
    if (!questionId) {
      ElMessage.warning(`第 ${index + 1} 题缺少题目编号，请刷新后重试`)
      return
    }
    const required = Number(question.required) === 1
    if (question.questionType === 'TEXT') {
      const text = (textDrafts.value[index] || '').trim()
      if (required && !text) {
        ElMessage.warning(`请填写第 ${index + 1} 题的意见与建议`)
        return
      }
      answers.push({ questionId, score: 0, answerText: text })
      continue
    }
    const score = Number(scoreDrafts.value[index] || 0)
    const max = Number(question.maxScore) || 100
    if (required && score <= 0) {
      ElMessage.warning(`请完成第 ${index + 1} 题的评分`)
      return
    }
    if (score < 0 || score > max) {
      ElMessage.warning(`第 ${index + 1} 题评分需在 0-${max} 之间`)
      return
    }
    answers.push({ questionId, score })
  }
  submitting.value = true
  try {
    await submitEval(currentTask.value.taskClassId, {
      answers,
      comment: commentDraft.value.trim() || undefined
    })
    ElMessage.success('评教提交成功，感谢你的反馈')
    evaluateVisible.value = false
    await loadTasks()
  } catch {
    // 错误信息已由 http 层提示。
  } finally {
    submitting.value = false
  }
}

onMounted(loadTasks)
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
  gap: 12px;
  flex-wrap: wrap;
}

.status-tabs :deep(.el-radio-button__inner) {
  border-radius: 10px;
  margin-right: 6px;
  border: 1px solid var(--jwc-border);
  box-shadow: none;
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

.eval-dialog-body {
  min-height: 200px;
}

.eval-meta {
  margin-bottom: 18px;
}

.eval-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

.question-label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--jwc-ink);
  font-weight: 600;
  line-height: 1.5;
}

.question-hint {
  color: var(--jwc-muted);
  font-size: 12px;
  margin-top: 4px;
}

.submitted-alert {
  margin-bottom: 16px;
}
</style>