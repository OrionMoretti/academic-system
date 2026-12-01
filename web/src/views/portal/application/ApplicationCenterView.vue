<template>
  <div class="page-wrap">
    <div class="page-heading">
      <div>
        <h2 class="page-title">申请中心</h2>
        <p class="page-subtitle">证明、转专业、免听、学分认定等 10 类申请统一提交与跟踪。</p>
      </div>
      <el-tag effect="plain" type="info">模块 9 · 一站式申请</el-tag>
    </div>

    <el-row :gutter="16" class="type-grid">
      <el-col v-for="item in types" :key="item.type" :xs="24" :sm="12" :md="8">
        <div class="type-card" @click="openApply(item)">
          <div class="type-icon">{{ item.name.slice(0, 2) }}</div>
          <div class="type-body">
            <strong>{{ item.name }}</strong>
            <span>{{ typeHint(item.type) }}</span>
          </div>
          <el-icon class="type-arrow"><ArrowRight /></el-icon>
        </div>
      </el-col>
    </el-row>

    <el-card shadow="never" class="main-card">
      <template #header>
        <div class="card-head"><span>我的申请</span><el-button text @click="loadMine">刷新</el-button></div>
      </template>
      <el-table v-loading="loading" :data="mine" stripe>
        <el-table-column prop="applyNo" label="申请编号" width="210" />
        <el-table-column prop="typeName" label="申请类型" min-width="180" />
        <el-table-column prop="applyTime" label="提交时间" width="170" />
        <el-table-column prop="status" label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PENDING'" type="danger" link @click="withdraw(row)">撤回</el-button>
            <el-button v-else type="primary" link @click="openDetail(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && mine.length === 0" description="还没有提交过申请" />
    </el-card>

    <el-dialog v-model="applyDialog" :title="currentType?.name || '提交申请'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" label-width="120px">
        <el-form-item v-for="field in fields" :key="field.key" :label="field.label" :required="field.required">
          <el-input
            v-if="field.kind === 'text'"
            v-model="form[field.key]"
            :placeholder="field.placeholder"
          />
          <el-input
            v-else-if="field.kind === 'textarea'"
            v-model="form[field.key]"
            type="textarea"
            :rows="3"
            :placeholder="field.placeholder"
          />
          <el-input-number
            v-else-if="field.kind === 'number'"
            v-model="form[field.key]"
            :min="0"
            :precision="field.key.includes('credits') || field.key.includes('Credits') ? 1 : 0"
            style="width: 100%"
          />
          <el-date-picker
            v-else-if="field.kind === 'date'"
            v-model="form[field.key]"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
          <el-select v-else-if="field.kind === 'select'" v-model="form[field.key]" style="width: 100%">
            <el-option v-for="opt in field.options" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-alert
        title="提交后将进入系部初审，请确保信息真实；审批进度可在“我的申请”查看。"
        type="info"
        :closable="false"
        show-icon
      />
      <template #footer>
        <el-button @click="applyDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交申请</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailDialog" title="申请详情" width="620px">
      <el-descriptions :column="2" border>
        <el-descriptions-item v-for="(value, key) in detail" :key="String(key)" :label="detailLabel(String(key))">
          {{ value ?? '-' }}
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowRight } from '@element-plus/icons-vue'
import {
  fetchApplicationDetail,
  fetchApplicationTypes,
  fetchMyApplications,
  submitApplication,
  withdrawApplication,
  type ApplicationRecord,
  type ApplicationType
} from '@/api/workflow'

type FormField = {
  key: string
  label: string
  kind: 'text' | 'textarea' | 'number' | 'date' | 'select'
  required?: boolean
  placeholder?: string
  options?: { label: string; value: string | number }[]
}

const types = ref<ApplicationType[]>([])
const mine = ref<ApplicationRecord[]>([])
const loading = ref(false)
const submitting = ref(false)
const applyDialog = ref(false)
const detailDialog = ref(false)
const currentType = ref<ApplicationType | null>(null)
const form = reactive<Record<string, unknown>>({})
const detail = ref<Record<string, unknown>>({})
const formRef = ref()

const fields = computed<FormField[]>(() => fieldMap[currentType.value?.type || ''] || [])

const fieldMap: Record<string, FormField[]> = {
  DIRECTION_SPLIT: [
    { key: 'targetDirectionId', label: '目标方向ID', kind: 'number', required: true },
    { key: 'studyTermId', label: '修读学期ID', kind: 'number', required: true },
    { key: 'reason', label: '申请理由', kind: 'textarea', required: true }
  ],
  MAJOR_TRANSFER: [
    { key: 'toMajorId', label: '转入专业ID', kind: 'number', required: true },
    { key: 'toClassId', label: '转入班级ID', kind: 'number' },
    { key: 'effectiveTermId', label: '生效学期ID', kind: 'number', required: true },
    { key: 'reason', label: '申请理由', kind: 'textarea', required: true }
  ],
  INNOVATION_CREDIT: [
    { key: 'sourceType', label: '成果类型', kind: 'select', required: true, options: [
      { label: '竞赛', value: 'COMPETITION' }, { label: '论文', value: 'PAPER' }, { label: '专利', value: 'PATENT' }, { label: '其他', value: 'OTHER' }
    ] },
    { key: 'title', label: '成果名称', kind: 'text', required: true },
    { key: 'credits', label: '申请学分', kind: 'number', required: true },
    { key: 'categoryId', label: '课程类别ID', kind: 'number', required: true },
    { key: 'remark', label: '说明', kind: 'textarea' }
  ],
  CERTIFICATE_PRINT: [
    { key: 'certificateType', label: '证明类型', kind: 'select', required: true, options: [
      { label: '在读证明', value: 'ENROLLMENT' }, { label: '成绩单', value: 'TRANSCRIPT' }, { label: '学籍证明', value: 'STUDENT_STATUS' }
    ] },
    { key: 'language', label: '语言', kind: 'select', options: [{ label: '中文', value: 'ZH' }, { label: '英文', value: 'EN' }] },
    { key: 'copies', label: '份数', kind: 'number' },
    { key: 'purpose', label: '用途', kind: 'text' }
  ],
  BANK_ACCOUNT_CHANGE: [
    { key: 'newBankName', label: '新开户行', kind: 'text', required: true },
    { key: 'newAccountNo', label: '新银行卡号', kind: 'text', required: true },
    { key: 'reason', label: '变更原因', kind: 'textarea', required: true }
  ],
  ATTENDANCE_EXEMPTION: [
    { key: 'termId', label: '学期ID', kind: 'number', required: true },
    { key: 'classId', label: '教学班ID', kind: 'number', required: true },
    { key: 'applyType', label: '申请类型', kind: 'select', required: true, options: [
      { label: '免听', value: '免听' }, { label: '间听', value: '间听' }, { label: '免修', value: '免修' }
    ] },
    { key: 'reason', label: '申请理由', kind: 'textarea', required: true },
    { key: 'conflictDesc', label: '冲突说明', kind: 'text' }
  ],
  VETERAN_EXEMPTION: [
    { key: 'courseId', label: '课程ID', kind: 'number', required: true },
    { key: 'enlistmentDate', label: '入伍日期', kind: 'date', required: true },
    { key: 'dischargeDate', label: '退役日期', kind: 'date', required: true },
    { key: 'reason', label: '申请理由', kind: 'textarea' }
  ],
  EARLY_GRADUATION: [
    { key: 'programId', label: '培养方案ID', kind: 'number', required: true },
    { key: 'expectedGraduationTermId', label: '预计毕业学期ID', kind: 'number', required: true },
    { key: 'reason', label: '申请理由', kind: 'textarea', required: true }
  ],
  CREDIT_OVERRIDE: [
    { key: 'termId', label: '学期ID', kind: 'number', required: true },
    { key: 'currentCredits', label: '当前已选学分', kind: 'number', required: true },
    { key: 'requestedCredits', label: '申请调整学分', kind: 'number', required: true },
    { key: 'overrideType', label: '类型', kind: 'select', required: true, options: [
      { label: '超学分上限', value: 'OVERLOAD' }, { label: '低于学分下限', value: 'UNDERLOAD' }
    ] },
    { key: 'reason', label: '申请理由', kind: 'textarea', required: true }
  ],
  EXTEND_STUDY: [
    { key: 'extendType', label: '延长类型', kind: 'select', required: true, options: [
      { label: '一般延长', value: 'GENERAL' }, { label: '辅修延长', value: 'MINOR' }
    ] },
    { key: 'requestedEndDate', label: '申请截止日期', kind: 'date', required: true },
    { key: 'reason', label: '申请理由', kind: 'textarea', required: true }
  ]
}

function typeHint(type: string) {
  const hints: Record<string, string> = {
    DIRECTION_SPLIT: '按培养方案选择专业方向',
    MAJOR_TRANSFER: '转入新专业并认定已修课程',
    INNOVATION_CREDIT: '竞赛、论文、专利折算创新学分',
    CERTIFICATE_PRINT: '在读证明 / 成绩单 / 学籍证明',
    BANK_ACCOUNT_CHANGE: '变更学费退费银行卡',
    ATTENDANCE_EXEMPTION: '免听、间听、免修申请',
    VETERAN_EXEMPTION: '退役士兵课程免修',
    EARLY_GRADUATION: '学分修满申请提前毕业',
    CREDIT_OVERRIDE: '超学分或低学分审批',
    EXTEND_STUDY: '延长学习年限申请'
  }
  return hints[type] || '在线提交，系部初审后教务复审'
}

async function loadMine() {
  loading.value = true
  try {
    mine.value = await fetchMyApplications()
  } finally {
    loading.value = false
  }
}

function openApply(item: ApplicationType) {
  currentType.value = item
  for (const key of Object.keys(form)) delete form[key]
  for (const field of fieldMap[item.type] || []) {
    form[field.key] = field.kind === 'number' ? null : ''
  }
  applyDialog.value = true
}

async function submit() {
  if (!currentType.value) return
  for (const field of fields.value) {
    if (field.required && (form[field.key] === '' || form[field.key] === null || form[field.key] === undefined)) {
      ElMessage.warning(`请填写${field.label}`)
      return
    }
  }
  submitting.value = true
  try {
    await submitApplication(currentType.value.type, { ...form })
    ElMessage.success('申请已提交，请等待系部初审')
    applyDialog.value = false
    await loadMine()
  } finally {
    submitting.value = false
  }
}

async function withdraw(row: ApplicationRecord) {
  await ElMessageBox.confirm('撤回后本次申请终止，确认撤回？', '撤回申请', { type: 'warning' })
  await withdrawApplication(String(row.type), row.id)
  ElMessage.success('已撤回')
  await loadMine()
}

async function openDetail(row: ApplicationRecord) {
  detail.value = await fetchApplicationDetail(String(row.type), row.id)
  detailDialog.value = true
}

function statusLabel(status: string) {
  const map: Record<string, string> = {
    PENDING: '审批中', APPROVED: '已通过', REJECTED: '已驳回', WITHDRAWN: '已撤回', COMPLETED: '已办结'
  }
  return map[status] || status
}

function statusType(status: string): 'success' | 'warning' | 'danger' | 'info' {
  if (status === 'APPROVED' || status === 'COMPLETED') return 'success'
  if (status === 'REJECTED') return 'danger'
  if (status === 'WITHDRAWN') return 'info'
  return 'warning'
}

function detailLabel(key: string) {
  const map: Record<string, string> = {
    applyNo: '申请编号', typeName: '申请类型', status: '状态', applyTime: '提交时间',
    reason: '申请理由', targetDirectionName: '目标方向', toMajorName: '转入专业',
    certificateType: '证明类型', language: '语言', copies: '份数', purpose: '用途',
    newBankName: '新开户行', newAccountNo: '新卡号', extendType: '延长类型',
    requestedEndDate: '申请截止日期', wfInstanceId: '流程实例'
  }
  return map[key] || key
}

onMounted(async () => {
  types.value = await fetchApplicationTypes()
  await loadMine()
})
</script>

<style scoped>
.page-wrap { max-width: 100%; margin: 0 auto; }
.page-heading { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 20px; }
.page-title { margin: 0; font-size: 24px; color: var(--jwc-ink); }
.page-subtitle { margin: 6px 0 0; color: var(--jwc-muted); font-size: 13px; }
.type-grid { margin-bottom: 18px; margin-left: 0 !important; margin-right: 0 !important; }
.type-card { background: #fff; border: 1px solid var(--jwc-border); border-radius: 16px; padding: 18px; display: flex; align-items: center; gap: 14px; cursor: pointer; margin-bottom: 14px; transition: 0.2s; }
.type-card:hover { transform: translateY(-2px); box-shadow: 0 10px 26px rgba(40, 80, 160, 0.1); border-color: #cfdcff; }
.type-icon { width: 44px; height: 44px; border-radius: 12px; background: linear-gradient(135deg, #2f6bff, #14b8d4); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 14px; flex-shrink: 0; }
.type-body { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.type-body strong { font-size: 14px; color: var(--jwc-ink); }
.type-body span { font-size: 12px; color: var(--jwc-muted); }
.type-arrow { margin-left: auto; color: #9aabc9; }
.main-card { border-radius: 18px; }
.card-head { display: flex; align-items: center; justify-content: space-between; font-weight: 600; }
</style>