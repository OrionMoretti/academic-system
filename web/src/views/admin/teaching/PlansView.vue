<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">开课计划</h2>
        <p class="page-subtitle">按学期维护开课计划，审核通过后可生成教学班，也支持从其他学期整批复制。</p>
      </div>
      <div class="heading-actions">
        <el-button :disabled="!filter.termId" @click="openCopyDialog">复制计划</el-button>
        <el-button type="primary" @click="openCreate">新建开课计划</el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="filter.termId" placeholder="学期" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="filter.deptId" placeholder="院系" clearable filterable class="filter" @change="applyFilters">
          <el-option v-for="item in deptOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="filter.status" placeholder="状态" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in planStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-input
          v-model="filter.keyword"
          class="keyword"
          placeholder="搜索计划编号 / 课程名称"
          clearable
          @keyup.enter="applyFilters"
        />
        <el-button type="primary" plain @click="applyFilters">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="计划编号" prop="planCode" min-width="140" />
        <el-table-column label="学期" min-width="130">
          <template #default="{ row }">{{ row.termName || row.termId }}</template>
        </el-table-column>
        <el-table-column label="课程" min-width="180">
          <template #default="{ row }">
            <div class="cell-title">{{ row.courseName || '-' }}</div>
            <div class="cell-sub">{{ row.courseCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="开课院系" min-width="130">
          <template #default="{ row }">{{ row.deptName || '-' }}</template>
        </el-table-column>
        <el-table-column label="专业/方向" min-width="150">
          <template #default="{ row }">
            {{ [row.majorName, row.directionName].filter(Boolean).join(' / ') || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="年级" prop="gradeYear" width="90" />
        <el-table-column label="计划班数" width="100" align="center">
          <template #default="{ row }">{{ row.expectedClassCount ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="已建班" width="90" align="center">
          <template #default="{ row }">{{ row.classCount ?? 0 }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="planStatus(row.status).type" effect="light">{{ planStatus(row.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="success" @click="submitPlan(row)">提交</el-button>
            <el-button v-if="row.status === 'SUBMITTED'" link type="success" @click="approvePlan(row)">通过</el-button>
            <el-button v-if="row.status === 'SUBMITTED'" link type="danger" @click="rejectPlan(row)">驳回</el-button>
            <el-button v-if="row.status === 'APPROVED'" link type="primary" @click="generateClasses(row)">
              生成教学班
            </el-button>
            <el-button v-if="row.status === 'APPROVED'" link type="warning" @click="cancelPlan(row)">取消</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="removePlan(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          background
          layout="total, sizes, prev, pager, next"
          :total="Number(total)"
          :page-sizes="[10, 20, 50]"
          @current-change="load"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 新建 / 编辑 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑开课计划' : '新建开课计划'"
      width="620px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="学期" prop="termId">
          <el-select v-model="form.termId" filterable placeholder="请选择学期" class="full">
            <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程" prop="courseId">
          <el-select v-model="form.courseId" filterable placeholder="请选择课程" class="full">
            <el-option
              v-for="item in courseOptions"
              :key="item.id"
              :label="item.code ? `${item.name}（${item.code}）` : item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="开课院系" prop="deptId">
          <el-select v-model="form.deptId" filterable placeholder="请选择院系" class="full">
            <el-option v-for="item in deptOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="专业">
          <el-select v-model="form.majorId" filterable clearable placeholder="可留空" class="full">
            <el-option v-for="item in majorOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="专业方向">
          <el-select v-model="form.directionId" filterable clearable placeholder="可留空" class="full">
            <el-option v-for="item in directionOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="年级">
          <el-select v-model="form.gradeYear" filterable clearable placeholder="可留空" class="full">
            <el-option v-for="item in gradeOptions" :key="item.id" :label="item.name" :value="item.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="计划班数">
          <el-input-number v-model="form.expectedClassCount" :min="1" :max="20" />
        </el-form-item>
        <el-form-item label="预计人数">
          <el-input-number v-model="form.expectedStudents" :min="0" :max="2000" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 复制计划 -->
    <el-dialog v-model="copyVisible" title="复制开课计划" width="480px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="源学期">
          <el-select v-model="copyForm.fromTermId" filterable class="full">
            <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标学期">
          <el-select v-model="copyForm.toTermId" filterable class="full">
            <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="开课院系">
          <el-select v-model="copyForm.deptId" filterable clearable placeholder="不选则复制全部" class="full">
            <el-option v-for="item in deptOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <p class="muted copy-tip">仅复制「已通过」的计划；已存在同课程同专业方向的计划会自动跳过。</p>
      <template #footer>
        <el-button @click="copyVisible = false">取消</el-button>
        <el-button type="primary" :loading="copying" @click="doCopy">开始复制</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { fetchCurrentTerm, fetchOptions, type BaseOption } from '@/api/base'
import {
  approveTeachingPlan,
  cancelTeachingPlan,
  copyTeachingPlans,
  createTeachingPlan,
  deleteTeachingPlan,
  fetchTeachingPlans,
  generateTeachingClasses,
  rejectTeachingPlan,
  submitTeachingPlan,
  updateTeachingPlan,
  type PlanSaveInput,
  type TeachingPlanRow
} from '@/api/teaching'
import { planStatus } from '@/utils/teachingLabels'

interface PlanForm {
  termId: string
  courseId: string
  deptId: string
  majorId: string
  directionId: string
  gradeYear: string
  expectedClassCount: number
  expectedStudents: number
  remark: string
}

const planStatusOptions = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'SUBMITTED', label: '待审核' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'CANCELED', label: '已取消' }
]

const loading = ref(false)
const saving = ref(false)
const copying = ref(false)
const rows = ref<TeachingPlanRow[]>([])
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref('0')

const filter = reactive({
  termId: '',
  deptId: '',
  status: '',
  keyword: ''
})

const termOptions = ref<BaseOption[]>([])
const deptOptions = ref<BaseOption[]>([])
const courseOptions = ref<BaseOption[]>([])
const majorOptions = ref<BaseOption[]>([])
const directionOptions = ref<BaseOption[]>([])
const gradeOptions = ref<BaseOption[]>([])

const dialogVisible = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()
const form = reactive<PlanForm>({
  termId: '',
  courseId: '',
  deptId: '',
  majorId: '',
  directionId: '',
  gradeYear: '',
  expectedClassCount: 1,
  expectedStudents: 0,
  remark: ''
})

const rules: FormRules = {
  termId: [{ required: true, message: '请选择学期', trigger: 'change' }],
  courseId: [{ required: true, message: '请选择课程', trigger: 'change' }],
  deptId: [{ required: true, message: '请选择开课院系', trigger: 'change' }]
}

const copyVisible = ref(false)
const copyForm = reactive({ fromTermId: '', toTermId: '', deptId: '' })

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchTeachingPlans({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      termId: filter.termId || undefined,
      deptId: filter.deptId || undefined,
      status: filter.status || undefined,
      keyword: filter.keyword.trim() || undefined
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function loadOptions(): Promise<void> {
  const [terms, depts, courses, majors, directions, grades] = await Promise.all([
    fetchOptions('term'),
    fetchOptions('dept'),
    fetchOptions('course'),
    fetchOptions('major'),
    fetchOptions('direction'),
    fetchOptions('grade')
  ])
  termOptions.value = terms
  deptOptions.value = depts
  courseOptions.value = courses
  majorOptions.value = majors
  directionOptions.value = directions
  gradeOptions.value = grades
  if (!filter.termId) {
    try {
      const current = await fetchCurrentTerm()
      filter.termId = current.id
      copyForm.fromTermId = current.id
    } catch {
      filter.termId = ''
    }
  }
  if (!copyForm.fromTermId) copyForm.fromTermId = filter.termId || termOptions.value[0]?.id || ''
  if (!copyForm.toTermId && termOptions.value.length > 1) {
    copyForm.toTermId = termOptions.value.find((item) => item.id !== copyForm.fromTermId)?.id ?? ''
  }
}

function applyFilters(): void {
  pageNum.value = 1
  void load()
}

function resetFilters(): void {
  filter.termId = ''
  filter.deptId = ''
  filter.status = ''
  filter.keyword = ''
  pageNum.value = 1
  void load()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void load()
}

function resetForm(): void {
  editingId.value = ''
  form.termId = filter.termId || ''
  form.courseId = ''
  form.deptId = ''
  form.majorId = ''
  form.directionId = ''
  form.gradeYear = ''
  form.expectedClassCount = 1
  form.expectedStudents = 0
  form.remark = ''
}

function openCreate(): void {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: TeachingPlanRow): void {
  editingId.value = row.id
  form.termId = row.termId
  form.courseId = row.courseId
  form.deptId = row.deptId
  form.majorId = row.majorId
  form.directionId = row.directionId
  form.gradeYear = row.gradeYear
  form.expectedClassCount = row.expectedClassCount || 1
  form.expectedStudents = row.expectedStudents || 0
  form.remark = row.remark
  dialogVisible.value = true
}

async function submitForm(): Promise<void> {
  const formEl = formRef.value
  if (!formEl) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return
  const payload: PlanSaveInput = {
    termId: form.termId,
    courseId: form.courseId,
    deptId: form.deptId,
    majorId: form.majorId || undefined,
    directionId: form.directionId || undefined,
    gradeYear: form.gradeYear || undefined,
    expectedClassCount: form.expectedClassCount,
    expectedStudents: form.expectedStudents,
    remark: form.remark || undefined
  }
  saving.value = true
  try {
    if (editingId.value) {
      await updateTeachingPlan(editingId.value, payload)
      ElMessage.success('开课计划已更新')
    } else {
      await createTeachingPlan(payload)
      ElMessage.success('开课计划已创建')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function submitPlan(row: TeachingPlanRow): Promise<void> {
  await ElMessageBox.confirm(`确认提交「${row.courseName || row.planCode}」开课计划进入审核？`, '提交确认', {
    type: 'warning'
  })
  await submitTeachingPlan(row.id)
  ElMessage.success('已提交审核')
  await load()
}

async function approvePlan(row: TeachingPlanRow): Promise<void> {
  await ElMessageBox.confirm(`确认通过「${row.courseName || row.planCode}」开课计划？`, '审核通过', {
    type: 'warning'
  })
  await approveTeachingPlan(row.id)
  ElMessage.success('审核已通过')
  await load()
}

async function rejectPlan(row: TeachingPlanRow): Promise<void> {
  const result = await ElMessageBox.prompt('请填写驳回原因', '驳回开课计划', {
    inputType: 'textarea',
    inputValidator: (value) => (value && value.trim() ? true : '驳回原因不能为空')
  })
  await rejectTeachingPlan(row.id, result.value.trim())
  ElMessage.success('已驳回')
  await load()
}

async function cancelPlan(row: TeachingPlanRow): Promise<void> {
  await ElMessageBox.confirm(`确认取消「${row.courseName || row.planCode}」开课计划？`, '取消计划', {
    type: 'warning'
  })
  await cancelTeachingPlan(row.id)
  ElMessage.success('计划已取消')
  await load()
}

async function removePlan(row: TeachingPlanRow): Promise<void> {
  await ElMessageBox.confirm(`删除后不可恢复，确认删除「${row.courseName || row.planCode}」？`, '删除开课计划', {
    type: 'warning'
  })
  await deleteTeachingPlan(row.id)
  ElMessage.success('已删除')
  await load()
}

async function generateClasses(row: TeachingPlanRow): Promise<void> {
  const result = await ElMessageBox.prompt('请输入要生成的教学班数量', '生成教学班', {
    inputValue: String(row.expectedClassCount || 1),
    inputPattern: /^[1-9]\d?$/,
    inputErrorMessage: '请输入 1-99 之间的整数'
  })
  const classCount = Number(result.value)
  const created = await generateTeachingClasses(row.id, classCount)
  const count = created.created ?? created.classIds?.length ?? classCount
  ElMessage.success(`已生成 ${count} 个教学班`)
  await load()
}

function openCopyDialog(): void {
  copyForm.fromTermId = filter.termId || termOptions.value[0]?.id || ''
  copyForm.toTermId = termOptions.value.find((item) => item.id !== copyForm.fromTermId)?.id ?? ''
  copyForm.deptId = filter.deptId
  copyVisible.value = true
}

async function doCopy(): Promise<void> {
  if (!copyForm.fromTermId || !copyForm.toTermId) {
    ElMessage.warning('请选择源学期与目标学期')
    return
  }
  if (copyForm.fromTermId === copyForm.toTermId) {
    ElMessage.warning('源学期与目标学期不能相同')
    return
  }
  copying.value = true
  try {
    const result = await copyTeachingPlans({
      fromTermId: copyForm.fromTermId,
      toTermId: copyForm.toTermId,
      deptId: copyForm.deptId || undefined
    })
    ElMessage.success(`复制完成：新增 ${result.created} 条，跳过 ${result.skipped} 条`)
    copyVisible.value = false
    applyFilters()
  } finally {
    copying.value = false
  }
}

onMounted(async () => {
  await loadOptions().catch(() => undefined)
  await load()
})
</script>

<style scoped>
.heading-actions {
  display: flex;
  gap: 10px;
}

.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.filters {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.keyword {
  width: 240px;
}

.filter {
  width: 170px;
}

.full {
  width: 100%;
}

.cell-title {
  font-weight: 600;
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.copy-tip {
  margin: 0 0 4px;
  font-size: 12px;
}
</style>