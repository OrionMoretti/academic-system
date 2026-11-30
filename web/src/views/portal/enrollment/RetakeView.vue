<template>
  <div class="page page-container">
    <div class="page-heading">
      <div>
        <h2 class="page-title">重修 / 刷分申请</h2>
        <p class="page-subtitle">
          对未通过课程申请重修或补修，对已及格课程申请刷分（重考）。申请提交后由教务审核，审核通过后按学分生成缴费账单。
        </p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="openCreate">新建申请</el-button>
        <el-button :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <el-alert
      class="tip"
      type="info"
      :closable="false"
      show-icon
      title="重修 / 补修仅限未通过课程；刷分仅限已及格课程；英语替换按学校规则在已及格英语课程中申请。待审核申请可自行取消。"
    />

    <el-card class="section-card" shadow="never">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane v-for="tab in tabOptions" :key="tab.value" :label="tab.label" :name="tab.value" />
      </el-tabs>

      <el-table :data="rows" v-loading="loading" border stripe size="small" empty-text="暂无重修申请记录">
        <el-table-column prop="applyNo" label="申请号" width="180" show-overflow-tooltip />
        <el-table-column label="课程" min-width="210">
          <template #default="{ row }">
            <div class="cell-main">{{ row.courseName }}</div>
            <div class="cell-sub">
              {{ row.courseCode || '—' }} · {{ row.credit }} 学分 · 第 {{ row.attemptNo }} 次修读
            </div>
          </template>
        </el-table-column>
        <el-table-column label="申请类型" width="110" align="center">
          <template #default="{ row }">{{ retakeTypeLabel(row.retakeType) }}</template>
        </el-table-column>
        <el-table-column label="原成绩" width="90" align="center">
          <template #default="{ row }">{{ row.originalScore || '—' }}</template>
        </el-table-column>
        <el-table-column label="费用" width="150" align="center">
          <template #default="{ row }">
            <span class="cell-main">¥ {{ row.feeAmount || '0.00' }}</span>
            <el-tag v-if="row.feeStatus" class="fee-tag" size="small" :type="feeStatusMeta(row.feeStatus).tag" effect="plain">
              {{ feeStatusMeta(row.feeStatus).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="retakeStatusMeta(row.status).tag" size="small" effect="plain">
              {{ retakeStatusMeta(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" width="170" align="center">
          <template #default="{ row }">{{ row.createdAt || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PENDING'"
              link
              type="danger"
              :loading="cancelingId === row.id"
              @click="handleCancel(row)"
            >
              取消
            </el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="Number(total)"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      title="新建重修 / 刷分申请"
      width="640px"
      destroy-on-close
      @closed="resetDialog"
    >
      <el-form label-width="96px">
        <el-form-item label="课程">
          <div class="course-picker">
            <el-input
              v-model="keyword"
              class="course-keyword"
              placeholder="按课程号 / 课程名搜索"
              clearable
              @keyup.enter="loadEligible"
              @clear="loadEligible"
            />
            <el-button :loading="eligibleLoading" @click="loadEligible">查询</el-button>
          </div>
          <el-select
            v-model="form.courseId"
            class="full"
            filterable
            :loading="eligibleLoading"
            placeholder="选择可申请课程"
            no-data-text="暂无可申请课程"
          >
            <el-option
              v-for="item in eligibleOptions"
              :key="item.courseId"
              :label="courseLabel(item)"
              :value="item.courseId"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="申请类型">
          <el-select v-model="form.retakeType" class="full" placeholder="选择申请类型">
            <el-option
              v-for="item in RETAKE_TYPE_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="申请原因">
          <el-input
            v-model="form.reason"
            type="textarea"
            :rows="2"
            maxlength="200"
            show-word-limit
            placeholder="选填，例如：课程未通过需重修提高成绩 / 刷分以提高绩点"
          />
        </el-form-item>

        <el-form-item label="费用试算">
          <div class="fee-preview" v-loading="feeLoading">
            <template v-if="feePreview">
              <div class="fee-row">
                <span>课程</span>
                <strong>{{ feePreview.courseName || selectedCourse?.courseName || '—' }}</strong>
              </div>
              <div class="fee-row">
                <span>学分 / 修读次数</span>
                <strong>
                  {{ feePreview.credit || selectedCourse?.credit || '—' }} 学分 · 第
                  {{ feePreview.attemptNo || selectedCourse?.attemptNo || '—' }} 次修读
                </strong>
              </div>
              <div class="fee-row">
                <span>学分单价</span>
                <strong>¥ {{ previewUnitPrice }}</strong>
              </div>
              <div class="fee-row">
                <span>应缴金额</span>
                <strong class="danger-text">¥ {{ feePreview.feeAmount || '0.00' }}</strong>
              </div>
              <p class="fee-desc">
                {{ feePreview.description || '费用按学分与修读次数计算，最终金额以审核通过后生成的账单为准。' }}
              </p>
            </template>
            <p v-else class="muted">选择课程与申请类型后自动试算费用。</p>
          </div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  RETAKE_STATUS_OPTIONS,
  RETAKE_TYPE_OPTIONS,
  cancelRetakeApply,
  createRetakeApply,
  feeStatusMeta,
  fetchRetakeApplies,
  fetchRetakeEligibleCourses,
  fetchRetakeFeePreview,
  retakeStatusMeta,
  type RetakeApplyInput,
  type RetakeApplyRecord,
  type RetakeEligibleCourse,
  type RetakeFeePreview
} from '@/api/enrollment'

interface RetakeForm {
  courseId: string
  retakeType: string
  reason: string
}

const tabOptions = [{ label: '全部申请', value: 'ALL' }, ...RETAKE_STATUS_OPTIONS]
const activeTab = ref('ALL')
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref('0')
const rows = ref<RetakeApplyRecord[]>([])
const loading = ref(false)
const cancelingId = ref('')

const dialogVisible = ref(false)
const submitting = ref(false)
const eligibleLoading = ref(false)
const keyword = ref('')
const eligible = ref<RetakeEligibleCourse[]>([])
const feePreview = ref<RetakeFeePreview | null>(null)
const feeLoading = ref(false)
const form = reactive<RetakeForm>({ courseId: '', retakeType: 'RETAKE', reason: '' })

const selectedCourse = computed<RetakeEligibleCourse | undefined>(() =>
  eligible.value.find((item) => item.courseId === form.courseId)
)

const eligibleOptions = computed(() => {
  const word = keyword.value.trim().toLowerCase()
  if (!word) return eligible.value
  return eligible.value.filter((item) =>
    `${item.courseCode} ${item.courseName}`.toLowerCase().includes(word)
  )
})

const previewUnitPrice = computed(() => {
  const preview = feePreview.value
  if (!preview) return '—'
  if (preview.unitPrice) return preview.unitPrice
  const credit = Number(preview.credit || selectedCourse.value?.credit || 0)
  if (credit > 0 && preview.feeAmount) {
    return (Number(preview.feeAmount) / credit).toFixed(2)
  }
  return '—'
})

function retakeTypeLabel(value: string): string {
  if (!value) return '—'
  return RETAKE_TYPE_OPTIONS.find((item) => item.value === value)?.label ?? value
}

function courseLabel(item: RetakeEligibleCourse): string {
  const credit = item.credit ? ` · ${item.credit} 学分` : ''
  return `${item.courseName}（${item.courseCode || '—'}）${credit}`
}

function activeStatus(): string | undefined {
  return activeTab.value === 'ALL' ? undefined : activeTab.value
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchRetakeApplies({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      status: activeStatus()
    })
    rows.value = page.records
    total.value = page.total
  } catch {
    rows.value = []
    total.value = '0'
  } finally {
    loading.value = false
  }
}

function handleTabChange(): void {
  pageNum.value = 1
  void load()
}

function handlePageChange(): void {
  void load()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void load()
}

async function loadEligible(): Promise<void> {
  eligibleLoading.value = true
  try {
    eligible.value = await fetchRetakeEligibleCourses(keyword.value.trim() || undefined)
  } catch {
    eligible.value = []
  } finally {
    eligibleLoading.value = false
  }
}

async function loadFeePreview(): Promise<void> {
  feePreview.value = null
  if (!form.courseId || !form.retakeType) return
  feeLoading.value = true
  try {
    feePreview.value = await fetchRetakeFeePreview({
      courseId: form.courseId,
      retakeType: form.retakeType
    })
  } catch {
    feePreview.value = null
  } finally {
    feeLoading.value = false
  }
}

watch(
  () => [form.courseId, form.retakeType] as const,
  () => {
    void loadFeePreview()
  }
)

function openCreate(): void {
  dialogVisible.value = true
  form.courseId = ''
  form.retakeType = 'RETAKE'
  form.reason = ''
  keyword.value = ''
  feePreview.value = null
  void loadEligible()
}

function resetDialog(): void {
  form.courseId = ''
  form.retakeType = 'RETAKE'
  form.reason = ''
  keyword.value = ''
  eligible.value = []
  feePreview.value = null
}

async function submitApply(): Promise<void> {
  if (!form.courseId) {
    ElMessage.warning('请选择要申请的课程')
    return
  }
  if (!form.retakeType) {
    ElMessage.warning('请选择申请类型')
    return
  }
  submitting.value = true
  try {
    const payload: RetakeApplyInput = {
      courseId: form.courseId,
      retakeType: form.retakeType,
      reason: form.reason.trim()
    }
    const gradeId = selectedCourse.value?.originalGradeId
    if (gradeId) payload.originalGradeId = gradeId
    await createRetakeApply(payload)
    ElMessage.success('申请已提交，请等待教务审核')
    dialogVisible.value = false
    activeTab.value = 'ALL'
    pageNum.value = 1
    await load()
  } catch {
    // 错误提示由 HTTP 拦截器统一处理
  } finally {
    submitting.value = false
  }
}

async function handleCancel(row: RetakeApplyRecord): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `确认取消申请「${row.courseName || row.applyNo}」？取消后如需重修需重新提交申请。`,
      '取消重修申请',
      { confirmButtonText: '确认取消', cancelButtonText: '再想想', type: 'warning' }
    )
  } catch {
    return
  }
  cancelingId.value = row.id
  try {
    await cancelRetakeApply(row.id)
    ElMessage.success('申请已取消')
    await load()
  } catch {
    // 错误提示由 HTTP 拦截器统一处理
  } finally {
    cancelingId.value = ''
  }
}

onMounted(() => {
  void load()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  gap: 10px;
}

.tip {
  margin-bottom: 16px;
}

.cell-main {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--jwc-muted);
}

.fee-tag {
  margin-left: 6px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.course-picker {
  display: flex;
  gap: 10px;
  width: 100%;
  margin-bottom: 10px;
}

.course-keyword {
  flex: 1;
}

.full {
  width: 100%;
}

.fee-preview {
  width: 100%;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1px dashed var(--jwc-border);
  background: #f7f9ff;
  min-height: 52px;
}

.fee-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 3px 0;
  font-size: 13px;
  color: var(--jwc-muted);
}

.fee-row strong {
  color: var(--jwc-ink);
  font-weight: 600;
}

.fee-desc {
  margin: 8px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--jwc-muted);
}

@media (max-width: 900px) {
  .course-picker {
    flex-direction: column;
  }
}
</style>