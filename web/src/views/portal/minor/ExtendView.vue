<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">辅修延长申请</h2>
        <p class="page-subtitle">
          辅修 / 微专业未能在最长修读年限内完成时，可提交延长申请；审批通过后同步更新学籍最长修读年限。
        </p>
      </div>
      <div class="heading-actions">
        <el-button @click="goMinor()">微专业中心</el-button>
        <el-button @click="goMyMinor()">我的项目</el-button>
      </div>
    </header>

    <div class="summary-grid">
      <div class="summary-item">
        <span class="label">我的申请</span>
        <span class="value">{{ myExtends.length }}</span>
      </div>
      <div class="summary-item">
        <span class="label">待审批</span>
        <span class="value primary">{{ pendingCount }}</span>
      </div>
      <div class="summary-item">
        <span class="label">已通过</span>
        <span class="value success">{{ approvedCount }}</span>
      </div>
    </div>

    <el-alert
      v-if="!loading && !hasApprovedProgram"
      class="notice"
      type="warning"
      :closable="false"
      show-icon
      title="暂无可延长的辅修项目"
      description="仅已通过审核的微专业 / 辅修项目可以发起延长申请，请先前往微专业中心提交申请。"
    />

    <el-card v-loading="submitting" class="section-card" shadow="never">
      <div class="card-header">
        <span>发起延长申请</span>
        <span class="card-tip">同一时间只能存在一条待审批申请，申请年限不超过 1 年</span>
      </div>
      <el-form
        ref="formRef"
        class="extend-form"
        :model="form"
        :rules="rules"
        label-width="100px"
        :disabled="!hasApprovedProgram"
      >
        <div class="form-grid">
          <el-form-item label="延长至" prop="requestedEndDate">
            <el-date-picker
              v-model="form.requestedEndDate"
              class="full"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择申请延长到的日期"
            />
          </el-form-item>
          <el-form-item label="当前参考" prop="requestedEndDate">
            <span class="cell-sub">{{ deadlineHint }}</span>
          </el-form-item>
        </div>
        <el-form-item label="申请理由" prop="reason">
          <el-input
            v-model="form.reason"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="说明未能按期完成辅修的原因与后续修读计划"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submitForm">提交申请</el-button>
          <el-button :disabled="!hasApprovedProgram" @click="resetForm">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card v-loading="loading" class="section-card" shadow="never">
      <div class="card-header">
        <span>我的延长申请</span>
        <span class="card-tip">待审批状态可撤回后重新提交</span>
      </div>
      <el-table :data="myExtends" stripe empty-text="暂无延长申请记录">
        <el-table-column prop="applyNo" label="申请单号" width="145" show-overflow-tooltip />
        <el-table-column label="延长至" width="120" align="center">
          <template #default="{ row }">{{ row.requestedEndDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="当前最长年限" width="130" align="center">
          <template #default="{ row }">{{ row.currentMaxEndDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="申请理由" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.reason || '-' }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="140">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="minorExtendStatus(row.status).type" effect="light" size="small">
              {{ minorExtendStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="审批意见" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PENDING'" link type="danger" @click="withdraw(row)">
              撤回
            </el-button>
            <span v-else class="cell-sub">-</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  fetchMyMinorExtends,
  fetchMyMinorPrograms,
  submitMinorExtend,
  withdrawMinorExtend
} from '@/api/minor'
import type { MinorApplyRow, MinorExtendRow } from '@/api/minor'
import { formatDateTime } from '@/utils/teachingLabels'
import { minorExtendStatus } from '@/utils/minorLabels'

defineOptions({ name: 'PortalMinorExtendView' })

const router = useRouter()

const loading = ref(false)
const submitting = ref(false)
const myExtends = ref<MinorExtendRow[]>([])
const myPrograms = ref<MinorApplyRow[]>([])
const formRef = ref<FormInstance>()

const form = reactive({ requestedEndDate: '', reason: '' })

const rules: FormRules = {
  requestedEndDate: [{ required: true, message: '请选择申请延长到的日期', trigger: 'change' }],
  reason: [
    { required: true, message: '请填写申请理由', trigger: 'blur' },
    { max: 500, message: '申请理由不能超过 500 字', trigger: 'blur' }
  ]
}

const pendingCount = computed(
  () => myExtends.value.filter((item) => item.status === 'PENDING').length
)
const approvedCount = computed(
  () => myExtends.value.filter((item) => item.status === 'APPROVED').length
)
const hasApprovedProgram = computed(
  () => myPrograms.value.some((item) => item.status === 'APPROVED')
)

const deadlineHint = computed(() => {
  const pending = myExtends.value.find((item) => item.status === 'PENDING')
  if (pending?.currentMaxEndDate) return `当前最长修读截止：${pending.currentMaxEndDate}`
  const approved = myPrograms.value.find((item) => item.status === 'APPROVED')
  return approved?.finishTime
    ? `辅修已通过，可申请不超过 1 年的延长；通过时间：${formatDateTime(approved.finishTime)}`
    : '可在选择日期后提交，系统将校验延长范围'
})

// ---------------------------------------------------------------------------
// 数据加载
// ---------------------------------------------------------------------------

async function load() {
  loading.value = true
  try {
    const [extendsList, programs] = await Promise.all([
      fetchMyMinorExtends(),
      fetchMyMinorPrograms()
    ])
    myExtends.value = extendsList
    myPrograms.value = programs
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.value = false
  }
}

// ---------------------------------------------------------------------------
// 提交 / 撤回
// ---------------------------------------------------------------------------

async function submitForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await submitMinorExtend({
      requestedEndDate: form.requestedEndDate,
      reason: form.reason.trim()
    })
    ElMessage.success('延长申请已提交，请等待审批')
    resetForm()
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    submitting.value = false
  }
}

function resetForm() {
  form.requestedEndDate = ''
  form.reason = ''
  formRef.value?.clearValidate()
}

async function withdraw(row: MinorExtendRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定撤回申请单「${row.applyNo || '-'}」的延长申请吗？撤回后可重新提交。`,
    '撤回申请',
    { type: 'warning', confirmButtonText: '撤回', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await withdrawMinorExtend(row.id)
    ElMessage.success('已撤回延长申请')
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

// ---------------------------------------------------------------------------
// 跳转
// ---------------------------------------------------------------------------

function goMinor() {
  void router.push('/portal/minor')
}

function goMyMinor() {
  void router.push('/portal/minor/my')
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

.notice {
  margin-top: 20px;
  border-radius: 12px;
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

.extend-form {
  max-width: 760px;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 12px;
}

.full {
  width: 100%;
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
  line-height: 1.6;
}
</style>