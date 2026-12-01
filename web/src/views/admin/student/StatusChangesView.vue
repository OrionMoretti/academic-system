<template>
  <div class="page">
    <div class="page-heading">
      <div>
        <h1 class="page-title">学籍异动</h1>
        <p class="page-subtitle">休学、复学、保留学籍、退学、入伍、转专业与专业分流的两级审核</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">发起异动申请</el-button>
    </div>

    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 160px">
            <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="query.changeType" clearable placeholder="全部" style="width: 160px">
            <el-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="load">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="changeNo" label="异动编号" width="175" />
        <el-table-column prop="studentNo" label="学号" width="115" />
        <el-table-column prop="studentName" label="姓名" width="95" />
        <el-table-column prop="changeType" label="类型" width="105">
          <template #default="{ row }">{{ typeLabel(row.changeType) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="180" show-overflow-tooltip />
        <el-table-column prop="effectiveDate" label="生效日期" width="115" />
        <el-table-column prop="targetMajorName" label="目标专业" min-width="130" />
        <el-table-column prop="status" label="状态" width="115">
          <template #default="{ row }"><el-tag :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="215" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'PENDING'" link type="primary" @click="deptAudit(row)">系部初审</el-button>
            <el-button v-if="row.status === 'DEPT_APPROVED'" link type="success" @click="academicAudit(row, true)">教务通过</el-button>
            <el-button v-if="row.status === 'DEPT_APPROVED'" link type="danger" @click="academicAudit(row, false)">驳回</el-button>
            <el-button v-if="['PENDING', 'DEPT_APPROVED'].includes(row.status)" link type="info" @click="withdraw(row)">撤回</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" class="pager" layout="total, sizes, prev, pager, next" :total="Number(total)" @change="load" />
    </el-card>

    <el-dialog v-model="dialog" title="发起学籍异动" width="600px">
      <el-form label-width="110px">
        <el-form-item label="学生"><StudentSelect v-model="form.studentId" /></el-form-item>
        <el-form-item label="异动类型">
          <el-select v-model="form.changeType" style="width: 100%">
            <el-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="生效日期"><el-date-picker v-model="form.effectiveDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <el-form-item v-if="form.changeType === 'SUSPEND'" label="预计复学"><el-date-picker v-model="form.expectedEndDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" /></el-form-item>
        <template v-if="['MAJOR_TRANSFER', 'DIRECTION_SPLIT'].includes(form.changeType)">
          <el-form-item label="目标专业">
            <el-select v-model="form.targetMajorId" filterable style="width: 100%">
              <el-option v-for="item in majorOptions" :key="String(item.id)" :label="labelOf(item)" :value="String(item.id)" />
            </el-select>
          </el-form-item>
          <el-form-item label="目标班级">
            <el-select v-model="form.targetClassId" filterable style="width: 100%">
              <el-option v-for="item in classOptions" :key="String(item.id)" :label="labelOf(item)" :value="String(item.id)" />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item label="原因"><el-input v-model="form.reason" type="textarea" :rows="3" maxlength="500" show-word-limit /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import StudentSelect from '@/components/StudentSelect.vue'
import { fetchBaseAll, type BaseRecord } from '@/api/base'
import { academicAuditStatusChange, deptAuditStatusChange, listStatusChanges, submitStatusChange, withdrawStatusChange } from '@/api/student'

const statusOptions = [
  { value: 'PENDING', label: '待系部初审' },
  { value: 'DEPT_APPROVED', label: '待教务复审' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'WITHDRAWN', label: '已撤回' }
]
const typeOptions = [
  { value: 'SUSPEND', label: '休学' },
  { value: 'RESUME', label: '复学' },
  { value: 'RETAIN', label: '保留学籍' },
  { value: 'WITHDRAW', label: '退学' },
  { value: 'ENLIST', label: '应征入伍' },
  { value: 'RETIRE', label: '退役复学' },
  { value: 'MAJOR_TRANSFER', label: '转专业' },
  { value: 'DIRECTION_SPLIT', label: '专业方向分流' }
]

const query = reactive<Record<string, any>>({ status: '', changeType: '', pageNum: 1, pageSize: 10 })
const rows = ref<Record<string, any>[]>([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const majorOptions = ref<BaseRecord[]>([])
const classOptions = ref<BaseRecord[]>([])
const form = reactive<Record<string, any>>({ studentId: '', changeType: 'SUSPEND', effectiveDate: '', expectedEndDate: '', targetMajorId: '', targetClassId: '', reason: '' })

function labelOf(item: BaseRecord) {
  return String(item.name ?? item.majorName ?? item.className ?? item.label ?? item.id)
}

function statusLabel(value: string) {
  return statusOptions.find((item) => item.value === value)?.label ?? value
}

function typeLabel(value: string) {
  return typeOptions.find((item) => item.value === value)?.label ?? value
}

function statusTag(value: string) {
  if (value === 'APPROVED') return 'success'
  if (value === 'REJECTED' || value === 'WITHDRAWN') return 'info'
  if (value === 'PENDING') return 'warning'
  return 'primary'
}

async function load() {
  loading.value = true
  try {
    const page = await listStatusChanges(query)
    rows.value = page.records
    total.value = Number(page.total)
  } finally {
    loading.value = false
  }
}

function reset() {
  query.status = ''
  query.changeType = ''
  query.pageNum = 1
  load()
}

async function openCreate() {
  Object.assign(form, { studentId: '', changeType: 'SUSPEND', effectiveDate: '', expectedEndDate: '', targetMajorId: '', targetClassId: '', reason: '' })
  if (majorOptions.value.length === 0) {
    majorOptions.value = await fetchBaseAll<BaseRecord>('majors', { status: 1 })
    classOptions.value = await fetchBaseAll<BaseRecord>('classes', { status: 1 })
  }
  dialog.value = true
}

async function submit() {
  saving.value = true
  try {
    await submitStatusChange(form)
    ElMessage.success('异动申请已提交，进入系部初审')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function deptAudit(row: Record<string, any>) {
  const { value } = await ElMessageBox.prompt('请输入系部初审意见（可留空）', '系部初审', { inputPlaceholder: '同意该生学籍异动申请' })
  await deptAuditStatusChange(row.id, { opinion: value })
  ElMessage.success('系部初审已通过，进入教务复审')
  load()
}

async function academicAudit(row: Record<string, any>, pass: boolean) {
  const { value } = await ElMessageBox.prompt(pass ? '请输入教务复审意见' : '请输入驳回原因', pass ? '教务复审通过' : '教务复审驳回', {
    inputPlaceholder: pass ? '同意，按规定办理' : '材料不齐，请补充',
    inputValidator: (value) => (pass || !!value?.trim()) || '驳回必须填写原因'
  })
  await academicAuditStatusChange(row.id, { opinion: value }, pass)
  ElMessage.success(pass ? '异动已生效' : '已驳回')
  load()
}

async function withdraw(row: Record<string, any>) {
  await ElMessageBox.confirm(`确认撤回 ${row.studentName} 的${typeLabel(row.changeType)}申请？`, '撤回申请', { type: 'warning' })
  await withdrawStatusChange(row.id)
  ElMessage.success('已撤回')
  load()
}

onMounted(load)
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 16px; }
.pager { margin-top: 16px; justify-content: flex-end; }
</style>