<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">微专业与辅修 · 项目管理</h2>
        <p class="page-subtitle">
          维护辅修学位 / 辅修专业 / 微专业项目；配置课程与学分要求后发布，学生方可在门户提交申请。
        </p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="openCreate()">
          <el-icon><Plus /></el-icon>
          新建项目
        </el-button>
      </div>
    </header>

    <div class="summary-grid">
      <div class="summary-item">
        <span class="label">项目总数</span>
        <span class="value primary">{{ page.total }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页草稿</span>
        <span class="value">{{ summary.draft }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页已发布</span>
        <span class="value success">{{ summary.published }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页已关闭</span>
        <span class="value muted-value">{{ summary.closed }}</span>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-input
          v-model="filters.keyword"
          class="keyword"
          placeholder="项目编号 / 名称"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-select v-model="filters.programType" class="filter" placeholder="项目类型" clearable>
          <el-option
            v-for="item in MINOR_PROGRAM_TYPE_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="filters.status" class="filter" placeholder="状态" clearable>
          <el-option
            v-for="item in MINOR_PROGRAM_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无微专业项目，点击右上角新建">
        <el-table-column prop="programCode" label="项目编号" width="160" show-overflow-tooltip />
        <el-table-column label="项目名称" min-width="170">
          <template #default="{ row }">
            <div class="cell-title">{{ row.programName }}</div>
            <div v-if="row.description" class="cell-sub">{{ row.description }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="minorProgramType(row.programType).type" effect="light" size="small">
              {{ minorProgramType(row.programType).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="学分要求" width="80" align="center">
          <template #default="{ row }">{{ row.requiredCredits || '-' }}</template>
        </el-table-column>
        <el-table-column label="GPA 门槛" width="80" align="center">
          <template #default="{ row }">{{ row.gpaThreshold || '-' }}</template>
        </el-table-column>
        <el-table-column label="申请时间" width="150">
          <template #default="{ row }">
            <div class="cell-sub">{{ formatDateTime(row.applyStartTime) || '-' }}</div>
            <div class="cell-sub">至 {{ formatDateTime(row.applyEndTime) || '-' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="minorProgramStatus(row.status).type" effect="light" size="small">
              {{ minorProgramStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="250">
          <template #default="{ row }">
            <el-button link type="primary" @click="openCourses(row)">课程设置</el-button>
            <el-button link type="primary" :disabled="row.status !== 'DRAFT'" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button link type="info" @click="checkProgram(row)">校验</el-button>
            <el-button
              v-if="row.status === 'DRAFT'"
              link
              type="success"
              @click="changeStatus(row, 'publish')"
            >
              发布
            </el-button>
            <el-button
              v-if="row.status === 'PUBLISHED'"
              link
              type="warning"
              @click="changeStatus(row, 'close')"
            >
              关闭
            </el-button>
            <el-button
              v-if="row.status === 'DRAFT'"
              link
              type="danger"
              @click="removeProgram(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page.pageNum"
          v-model:page-size="page.pageSize"
          :total="page.total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="load"
          @size-change="handleSearch"
        />
      </div>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑项目' : '新建项目'"
      width="760px"
      destroy-on-close
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <div class="form-grid">
          <el-form-item label="项目编号" prop="programCode">
            <el-input v-model="form.programCode" maxlength="32" placeholder="如 MINOR-SE-2025" />
          </el-form-item>
          <el-form-item label="项目名称" prop="programName">
            <el-input v-model="form.programName" maxlength="200" placeholder="请输入项目名称" />
          </el-form-item>
          <el-form-item label="项目类型" prop="programType">
            <el-select v-model="form.programType" class="full" placeholder="请选择项目类型">
              <el-option
                v-for="item in MINOR_PROGRAM_TYPE_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="开设院系" prop="deptId">
            <el-select
              v-model="form.deptId"
              class="full"
              filterable
              placeholder="请选择开设院系"
              :loading="optionLoading"
            >
              <el-option
                v-for="item in deptOptions"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="学分要求" prop="requiredCredits">
            <el-input v-model="form.requiredCredits" placeholder="如 30，需为 0.5 的倍数" />
          </el-form-item>
          <el-form-item label="GPA 门槛" prop="gpaThreshold">
            <el-input v-model="form.gpaThreshold" placeholder="0 ~ 5，如 3.0" />
          </el-form-item>
          <el-form-item label="申请开始" prop="applyStartTime">
            <el-date-picker
              v-model="form.applyStartTime"
              class="full"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="请选择申请开始时间"
            />
          </el-form-item>
          <el-form-item label="申请截止" prop="applyEndTime">
            <el-date-picker
              v-model="form.applyEndTime"
              class="full"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="请选择申请截止时间"
            />
          </el-form-item>
          <el-form-item label="修读年限" prop="studyDurationYears">
            <el-input v-model="form.studyDurationYears" placeholder="选填，如 2" />
          </el-form-item>
        </div>
        <el-form-item label="项目简介" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="简要说明培养目标与修读要求"
          />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="500"
            show-word-limit
            placeholder="选填"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="courseDialogVisible"
      title="课程设置"
      width="980px"
      destroy-on-close
      @closed="resetCourses"
    >
      <div class="course-head">
        <div class="course-current">
          <span class="course-name">{{ courseProgramName }}</span>
          <span class="cell-sub">要求学分：{{ courseRequiredCredits || '-' }}</span>
        </div>
        <el-button type="primary" plain size="small" @click="addCourseRow">新增课程</el-button>
      </div>
      <el-table
        v-loading="courseLoading"
        :data="courseRows"
        stripe
        size="small"
        max-height="380"
        empty-text="尚未配置课程，点击「新增课程」添加"
      >
        <el-table-column label="课程" min-width="240">
          <template #default="{ row }">
            <el-select
              v-model="row.courseId"
              class="full"
              filterable
              placeholder="选择课程"
              :loading="optionLoading"
            >
              <el-option
                v-for="item in courseOptions"
                :key="item.id"
                :label="item.code ? `${item.code} ${item.name}` : item.name"
                :value="item.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="学期" width="90">
          <template #default="{ row }">
            <el-input v-model="row.termNo" placeholder="1" />
          </template>
        </el-table-column>
        <el-table-column label="学分" width="90">
          <template #default="{ row }">
            <el-input v-model="row.credit" placeholder="如 2" />
          </template>
        </el-table-column>
        <el-table-column label="考核方式" width="130">
          <template #default="{ row }">
            <el-select v-model="row.assessType" class="full" placeholder="考核" clearable>
              <el-option
                v-for="item in ASSESS_TYPE_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="排序" width="80">
          <template #default="{ row }">
            <el-input v-model="row.sortNo" placeholder="1" />
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.remark" maxlength="500" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeCourseRow($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="course-tip">
        课程学分合计必须等于项目学分要求（{{ courseRequiredCredits || '-' }} 学分）后才能发布。
      </div>
      <template #footer>
        <el-button @click="courseDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="courseSaving" @click="submitCourses">保存课程</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  closeMinorProgram,
  createMinorProgram,
  deleteMinorProgram,
  fetchMinorProgramDetail,
  fetchMinorPrograms,
  publishMinorProgram,
  saveMinorProgramCourses,
  updateMinorProgram,
  validateMinorProgram
} from '@/api/minor'
import type {
  MinorCourseSaveItem,
  MinorProgramCourseRow,
  MinorProgramRow,
  MinorProgramSaveInput
} from '@/api/minor'
import { fetchOptions } from '@/api/base'
import type { BaseOption } from '@/api/base'
import { formatDateTime } from '@/utils/teachingLabels'
import {
  ASSESS_TYPE_OPTIONS,
  MINOR_PROGRAM_STATUS_OPTIONS,
  MINOR_PROGRAM_TYPE_OPTIONS,
  minorProgramStatus,
  minorProgramType
} from '@/utils/minorLabels'

defineOptions({ name: 'AdminMinorProgramsView' })

interface CourseFormRow {
  key: number
  courseId: string
  termNo: string
  credit: string
  assessType: string
  sortNo: string
  remark: string
}

let courseRowSeed = 0

const loading = ref(false)
const saving = ref(false)
const rows = ref<MinorProgramRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const filters = reactive({ keyword: '', programType: '', status: '' })

const deptOptions = ref<BaseOption[]>([])
const courseOptions = ref<BaseOption[]>([])
const optionLoading = ref(false)
let optionsLoaded = false

const dialogVisible = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()

function createEmptyForm(): MinorProgramSaveInput {
  return {
    programCode: '',
    programName: '',
    programType: 'MINOR_DEGREE',
    deptId: '',
    requiredCredits: '',
    gpaThreshold: '3.0',
    applyStartTime: '',
    applyEndTime: '',
    studyDurationYears: '',
    description: '',
    remark: ''
  }
}

const form = reactive<MinorProgramSaveInput>(createEmptyForm())

const rules: FormRules = {
  programCode: [{ required: true, message: '请输入项目编号', trigger: 'blur' }],
  programName: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  programType: [{ required: true, message: '请选择项目类型', trigger: 'change' }],
  deptId: [{ required: true, message: '请选择开设院系', trigger: 'change' }],
  requiredCredits: [
    { required: true, message: '请输入学分要求', trigger: 'blur' },
    {
      validator: (_rule, value: string, callback) => {
        const credit = Number(value)
        if (!Number.isFinite(credit) || credit <= 0) {
          callback(new Error('学分要求必须大于 0'))
          return
        }
        if (Math.round(credit * 2) !== credit * 2) {
          callback(new Error('学分要求必须为 0.5 的倍数'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  gpaThreshold: [
    { required: true, message: '请输入 GPA 门槛', trigger: 'blur' },
    {
      validator: (_rule, value: string, callback) => {
        const gpa = Number(value)
        if (!Number.isFinite(gpa) || gpa < 0 || gpa > 5) {
          callback(new Error('GPA 门槛需在 0 ~ 5 之间'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  applyStartTime: [{ required: true, message: '请选择申请开始时间', trigger: 'change' }],
  applyEndTime: [
    { required: true, message: '请选择申请截止时间', trigger: 'change' },
    {
      validator: (_rule, value: string, callback) => {
        if (value && form.applyStartTime && value <= form.applyStartTime) {
          callback(new Error('申请截止时间必须晚于开始时间'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ]
}

const summary = computed(() => ({
  draft: rows.value.filter((item) => item.status === 'DRAFT').length,
  published: rows.value.filter((item) => item.status === 'PUBLISHED').length,
  closed: rows.value.filter((item) => item.status === 'CLOSED').length
}))

async function load() {
  loading.value = true
  try {
    const data = await fetchMinorPrograms({
      pageNum: page.pageNum,
      pageSize: page.pageSize,
      keyword: filters.keyword || undefined,
      programType: filters.programType || undefined,
      status: filters.status || undefined
    })
    rows.value = data.records
    page.total = Number(data.total) || 0
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.pageNum = 1
  void load()
}

function handleReset() {
  filters.keyword = ''
  filters.programType = ''
  filters.status = ''
  page.pageNum = 1
  void load()
}

async function ensureOptions() {
  if (optionsLoaded || optionLoading.value) return
  optionLoading.value = true
  try {
    const [depts, courses] = await Promise.all([fetchOptions('dept'), fetchOptions('course')])
    deptOptions.value = depts
    courseOptions.value = courses
    optionsLoaded = true
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    optionLoading.value = false
  }
}

function openCreate() {
  editingId.value = ''
  Object.assign(form, createEmptyForm())
  dialogVisible.value = true
  void ensureOptions()
}

function openEdit(row: MinorProgramRow) {
  editingId.value = row.id
  Object.assign(form, {
    programCode: row.programCode,
    programName: row.programName,
    programType: row.programType,
    deptId: row.deptId,
    requiredCredits: row.requiredCredits,
    gpaThreshold: row.gpaThreshold,
    applyStartTime: row.applyStartTime,
    applyEndTime: row.applyEndTime,
    studyDurationYears: row.studyDurationYears ?? '',
    description: row.description ?? '',
    remark: row.remark ?? ''
  })
  dialogVisible.value = true
  void ensureOptions()
}

function resetForm() {
  editingId.value = ''
  Object.assign(form, createEmptyForm())
  formRef.value?.clearValidate()
}

function buildPayload(): MinorProgramSaveInput {
  const trim = (value?: string) => (value && value.trim() ? value.trim() : undefined)
  return {
    programCode: (form.programCode || '').trim(),
    programName: (form.programName || '').trim(),
    programType: form.programType,
    deptId: form.deptId,
    requiredCredits: (form.requiredCredits || '').trim(),
    gpaThreshold: (form.gpaThreshold || '').trim(),
    applyStartTime: (form.applyStartTime || '').trim(),
    applyEndTime: (form.applyEndTime || '').trim(),
    studyDurationYears: trim(form.studyDurationYears),
    description: trim(form.description),
    remark: trim(form.remark)
  }
}

async function submitForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (editingId.value) {
      await updateMinorProgram(editingId.value, buildPayload())
      ElMessage.success('项目已更新')
    } else {
      await createMinorProgram(buildPayload())
      ElMessage.success('项目已创建，请配置课程后发布')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    saving.value = false
  }
}

async function changeStatus(row: MinorProgramRow, action: 'publish' | 'close') {
  const text =
    action === 'publish'
      ? {
          title: '发布项目',
          content: `确定发布「${row.programName}」吗？发布后学生即可提交申请。`
        }
      : {
          title: '关闭项目',
          content: `确定关闭「${row.programName}」吗？关闭后学生不能再提交申请。`
        }
  const confirmed = await ElMessageBox.confirm(text.content, text.title, {
    type: 'warning',
    confirmButtonText: '确定',
    cancelButtonText: '取消'
  })
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    if (action === 'publish') await publishMinorProgram(row.id)
    if (action === 'close') await closeMinorProgram(row.id)
    ElMessage.success(text.title + '成功')
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function removeProgram(row: MinorProgramRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定删除「${row.programName}」吗？仅草稿且未被申请引用的项目可删除，删除后不可恢复。`,
    '删除项目',
    { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await deleteMinorProgram(row.id)
    ElMessage.success('项目已删除')
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function checkProgram(row: MinorProgramRow) {
  try {
    const result = await validateMinorProgram(row.id)
    const errors = result.errors ?? []
    if (errors.length > 0) {
      window.alert(`「${row.programName}」校验发现以下问题：\n\n${errors.join('\n')}`)
      return
    }
    if (!result.valid) {
      window.alert(
        `「${row.programName}」校验未通过：\n\n课程数：${result.courseCount}\n课程学分合计：${result.courseCredits}\n项目要求学分：${result.requiredCredits}\n\n请检查课程配置与学分合计是否一致。`
      )
      return
    }
    window.alert(
      `「${row.programName}」校验通过：\n\n课程数：${result.courseCount}\n课程学分合计：${result.courseCredits}\n项目要求学分：${result.requiredCredits}`
    )
  } catch {
    // 错误提示由 http 层统一处理
  }
}

// ---------------------------------------------------------------------------
// 课程设置弹窗
// ---------------------------------------------------------------------------

const courseDialogVisible = ref(false)
const courseLoading = ref(false)
const courseSaving = ref(false)
const courseRows = ref<CourseFormRow[]>([])
const courseProgramId = ref('')
const courseProgramName = ref('')
const courseRequiredCredits = ref('')

function mapCourseRow(row: MinorProgramCourseRow): CourseFormRow {
  courseRowSeed += 1
  return {
    key: courseRowSeed,
    courseId: row.courseId,
    termNo: row.termNo === undefined || row.termNo === null ? '' : String(row.termNo),
    credit: row.credit,
    assessType: row.assessType ?? '',
    sortNo: row.sortNo === undefined || row.sortNo === null ? '' : String(row.sortNo),
    remark: row.remark ?? ''
  }
}

async function openCourses(row: MinorProgramRow) {
  courseProgramId.value = row.id
  courseProgramName.value = row.programName
  courseRequiredCredits.value = row.requiredCredits
  courseDialogVisible.value = true
  courseLoading.value = true
  try {
    const [detail] = await Promise.all([fetchMinorProgramDetail(row.id), ensureOptions()])
    courseProgramName.value = detail.programName || row.programName
    courseRequiredCredits.value = detail.requiredCredits || row.requiredCredits
    courseRows.value = detail.courses.map(mapCourseRow)
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    courseLoading.value = false
  }
}

function addCourseRow() {
  courseRowSeed += 1
  courseRows.value.push({
    key: courseRowSeed,
    courseId: '',
    termNo: String(courseRows.value.length + 1),
    credit: '',
    assessType: '',
    sortNo: String(courseRows.value.length + 1),
    remark: ''
  })
}

function removeCourseRow(index: number) {
  courseRows.value.splice(index, 1)
}

function resetCourses() {
  courseRows.value = []
  courseProgramId.value = ''
  courseProgramName.value = ''
  courseRequiredCredits.value = ''
}

async function submitCourses() {
  if (courseRows.value.length === 0) {
    ElMessage.warning('请至少添加一门课程')
    return
  }
  const payload: MinorCourseSaveItem[] = []
  for (const [index, row] of courseRows.value.entries()) {
    if (!row.courseId) {
      ElMessage.warning(`第 ${index + 1} 行未选择课程`)
      return
    }
    const credit = Number(row.credit)
    if (!Number.isFinite(credit) || credit <= 0) {
      ElMessage.warning(`第 ${index + 1} 行学分不合法`)
      return
    }
    payload.push({
      courseId: row.courseId,
      termNo: row.termNo ? row.termNo : undefined,
      credit: row.credit.trim(),
      assessType: row.assessType || undefined,
      sortNo: row.sortNo ? row.sortNo : undefined,
      remark: row.remark.trim() || undefined
    })
  }

  const courseIds = payload.map((item) => item.courseId)
  if (new Set(courseIds).size !== courseIds.length) {
    ElMessage.warning('课程不能重复，请检查后重试')
    return
  }

  courseSaving.value = true
  try {
    await saveMinorProgramCourses(courseProgramId.value, payload)
    ElMessage.success('课程设置已保存')
    courseDialogVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    courseSaving.value = false
  }
}

onMounted(() => {
  void load()
})
</script>

<style scoped>
.panel {
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
  box-shadow: var(--jwc-shadow);
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.keyword {
  width: 240px;
}

.filter {
  width: 150px;
}

.cell-title {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
  line-height: 1.5;
}

.muted-value {
  color: var(--jwc-muted);
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 12px;
}

.full {
  width: 100%;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.course-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.course-current {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.course-name {
  color: var(--jwc-ink);
  font-weight: 700;
}

.course-tip {
  margin-top: 12px;
  color: var(--jwc-muted);
  font-size: 12px;
}
</style>