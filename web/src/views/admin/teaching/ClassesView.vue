<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">教学班管理</h2>
        <p class="page-subtitle">维护教学班基本信息、任课教师、开课范围与学生/教材数据，支持开班、停班与删除。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="openCreate">新建教学班</el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="filter.termId" placeholder="学期" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="filter.deptId" placeholder="开课院系" clearable filterable class="filter" @change="applyFilters">
          <el-option v-for="item in deptOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="filter.status" placeholder="状态" clearable class="filter" @change="applyFilters">
          <el-option label="开放中" value="OPEN" />
          <el-option label="已停班" value="CLOSED" />
          <el-option label="已取消" value="CANCELED" />
        </el-select>
        <el-input
          v-model="filter.keyword"
          class="keyword"
          placeholder="搜索班号 / 班级名称 / 课程"
          clearable
          @keyup.enter="applyFilters"
        />
        <el-button type="primary" plain @click="applyFilters">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="班号" prop="classCode" min-width="150" />
        <el-table-column label="教学班" prop="className" min-width="180" />
        <el-table-column label="课程" min-width="160">
          <template #default="{ row }">
            <div class="cell-title">{{ row.courseName || '-' }}</div>
            <div class="cell-sub">{{ row.courseCode }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag :type="classType(row.classType).type" effect="light">{{ classType(row.classType).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="学分/学时" width="110" align="center">
          <template #default="{ row }">{{ row.credit || '-' }} / {{ row.totalHours || '-' }}</template>
        </el-table-column>
        <el-table-column label="人数" width="100" align="center">
          <template #default="{ row }">{{ row.selectedCount || 0 }} / {{ row.capacity || '-' }}</template>
        </el-table-column>
        <el-table-column label="主讲教师" min-width="110">
          <template #default="{ row }">{{ row.mainTeacherName || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="classStatus(row.status).type" effect="light">{{ classStatus(row.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情/编辑</el-button>
            <el-button v-if="row.status === 'OPEN'" link type="warning" @click="toggleStatus(row, 'CLOSED')">停班</el-button>
            <el-button v-if="row.status === 'CLOSED'" link type="success" @click="toggleStatus(row, 'OPEN')">开班</el-button>
            <el-button link type="danger" @click="removeClass(row)">删除</el-button>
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

    <el-drawer
      v-model="drawerVisible"
      :title="editingId ? '教学班详情' : '新建教学班'"
      size="780px"
      destroy-on-close
      @closed="handleDrawerClosed"
    >
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane label="基本信息" name="basic">
          <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="basic-form">
            <el-form-item label="开课计划" prop="planId">
              <el-select
                v-model="form.planId"
                filterable
                placeholder="选择已通过的开课计划"
                class="full"
                @change="handlePlanChange"
              >
                <el-option
                  v-for="plan in planOptions"
                  :key="plan.id"
                  :label="`${plan.planCode || plan.courseName} · ${plan.courseName}${plan.deptName ? ` · ${plan.deptName}` : ''}`"
                  :value="plan.id"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="班号">
              <el-input v-model="form.classCode" placeholder="留空时由后端按规则生成" maxlength="40" />
            </el-form-item>
            <el-form-item label="班级名称">
              <el-input v-model="form.className" placeholder="如 2023级软件工程1班" maxlength="80" />
            </el-form-item>
            <el-form-item label="学期" prop="termId">
              <el-select v-model="form.termId" filterable class="full">
                <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="课程" prop="courseId">
              <el-select v-model="form.courseId" filterable class="full">
                <el-option
                  v-for="item in courseOptions"
                  :key="item.id"
                  :label="item.code ? `${item.name}（${item.code}）` : item.name"
                  :value="item.id"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="开课院系" prop="deptId">
              <el-select v-model="form.deptId" filterable class="full">
                <el-option v-for="item in deptOptions" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="班级类型">
              <el-select v-model="form.classType" class="full">
                <el-option v-for="item in CLASS_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="学分">
              <el-input v-model="form.credit" placeholder="如 3.0" maxlength="10" class="mini" />
            </el-form-item>
            <el-form-item label="总学时">
              <el-input-number v-model="form.totalHours" :min="0" :max="200" />
            </el-form-item>
            <el-form-item label="容量">
              <el-input-number v-model="form.capacity" :min="1" :max="1000" />
            </el-form-item>
            <el-form-item label="主讲教师">
              <el-select v-model="form.mainTeacherId" filterable clearable placeholder="可留空" class="full">
                <el-option v-for="item in teacherOptions" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="校区">
              <el-input v-model="form.campus" placeholder="如 主校区" maxlength="40" />
            </el-form-item>
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
            </el-form-item>
          </el-form>
          <div class="basic-actions">
            <el-button @click="drawerVisible = false">关闭</el-button>
            <el-button type="primary" :loading="savingBase" @click="saveBase">保存基本信息</el-button>
          </div>
        </el-tab-pane>

        <el-tab-pane v-if="editingId" label="任课教师" name="teachers">
          <div class="tab-toolbar">
            <span class="muted">至少保留一名主讲教师，同一教师不可重复。</span>
            <el-button size="small" @click="addTeacherRow">添加教师</el-button>
          </div>
          <el-table :data="teacherRows" size="small" stripe v-loading="tabLoading">
            <el-table-column label="教师" min-width="180">
              <template #default="{ row }">
                <el-select v-model="row.teacherId" filterable size="small" placeholder="选择教师" class="full">
                  <el-option v-for="item in teacherOptions" :key="item.id" :label="item.name" :value="item.id" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="角色" width="130">
              <template #default="{ row }">
                <el-select v-model="row.teacherRole" size="small">
                  <el-option v-for="item in TEACHER_ROLE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="授课学时" width="130">
              <template #default="{ row }">
                <el-input-number v-model="row.teachHours" size="small" :min="0" :max="400" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ $index }">
                <el-button link type="danger" @click="teacherRows.splice($index, 1)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="tab-actions">
            <el-button type="primary" :loading="savingTab" @click="saveTeachers">保存任课教师</el-button>
          </div>
        </el-tab-pane>

        <el-tab-pane v-if="editingId" label="开课范围" name="scopes">
          <ClassScopeEditor
            v-model="scopeRows"
            :class-options="classOptions"
            :major-options="majorOptions"
            :direction-options="directionOptions"
          />
          <div class="tab-actions">
            <el-button type="primary" :loading="savingTab" @click="saveScopes">保存开课范围</el-button>
          </div>
        </el-tab-pane>

        <el-tab-pane v-if="editingId" label="学生名单" name="students">
          <el-table :data="studentRows" size="small" stripe v-loading="tabLoading">
            <el-table-column label="学号" prop="studentNo" min-width="130" />
            <el-table-column label="姓名" prop="studentName" min-width="100" />
            <el-table-column label="行政班" prop="className" min-width="140" />
            <el-table-column label="专业" prop="majorName" min-width="140" />
            <el-table-column label="选课类型" prop="selectType" width="100" />
            <el-table-column label="状态" prop="status" width="90" />
          </el-table>
          <el-empty
            v-if="!tabLoading && studentRows.length === 0"
            description="暂无学生名单，选课数据将在模块 4 上线后同步"
          />
        </el-tab-pane>

        <el-tab-pane v-if="editingId" label="教材" name="textbooks">
          <el-table :data="textbookRows" size="small" stripe v-loading="tabLoading">
            <el-table-column label="教材名称" prop="textbookName" min-width="200" />
            <el-table-column label="书号" prop="textbookCode" min-width="140" />
            <el-table-column label="必订" width="80">
              <template #default="{ row }">{{ row.orderRequired ? '是' : '否' }}</template>
            </el-table-column>
            <el-table-column label="折扣价" prop="discountPrice" width="100" />
          </el-table>
          <el-empty
            v-if="!tabLoading && textbookRows.length === 0"
            description="暂无教材数据，教材征订将在模块 4 开放"
          />
        </el-tab-pane>
      </el-tabs>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { fetchOptions, type BaseOption } from '@/api/base'
import {
  deleteTeachingClass,
  fetchClassScopes,
  fetchClassStudents,
  fetchClassTeachers,
  fetchClassTextbooks,
  fetchTeachingClassDetail,
  fetchTeachingClasses,
  fetchTeachingPlans,
  saveClassScopes,
  saveClassTeachers,
  updateTeachingClass,
  updateTeachingClassStatus,
  createTeachingClass,
  type ClassSaveInput,
  type ClassStudentRow,
  type ClassStatus,
  type ClassTeacherRow,
  type ClassTextbookRow,
  type TeachingClassRow,
  type TeachingPlanRow,
  type TeachingScopeItem
} from '@/api/teaching'
import ClassScopeEditor from '@/components/teaching/ClassScopeEditor.vue'
import { CLASS_TYPE_OPTIONS, TEACHER_ROLE_OPTIONS, classStatus, classType } from '@/utils/teachingLabels'

interface ClassForm {
  planId: string
  classCode: string
  className: string
  termId: string
  courseId: string
  deptId: string
  classType: string
  credit: string
  totalHours: number
  capacity: number
  mainTeacherId: string
  campus: string
  remark: string
}

interface EditableTeacher {
  teacherId: string
  teacherRole: string
  teachHours: number
}

const loading = ref(false)
const rows = ref<TeachingClassRow[]>([])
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
const teacherOptions = ref<BaseOption[]>([])
const classOptions = ref<BaseOption[]>([])
const majorOptions = ref<BaseOption[]>([])
const directionOptions = ref<BaseOption[]>([])
const planOptions = ref<TeachingPlanRow[]>([])

const drawerVisible = ref(false)
const editingId = ref('')
const editingRow = ref<TeachingClassRow | null>(null)
const activeTab = ref('basic')
const formRef = ref<FormInstance>()
const form = reactive<ClassForm>({
  planId: '',
  classCode: '',
  className: '',
  termId: '',
  courseId: '',
  deptId: '',
  classType: 'NORMAL',
  credit: '',
  totalHours: 0,
  capacity: 60,
  mainTeacherId: '',
  campus: '',
  remark: ''
})

const rules: FormRules = {
  planId: [{ required: true, message: '请选择开课计划', trigger: 'change' }],
  termId: [{ required: true, message: '请选择学期', trigger: 'change' }],
  courseId: [{ required: true, message: '请选择课程', trigger: 'change' }],
  deptId: [{ required: true, message: '请选择开课院系', trigger: 'change' }]
}

const savingBase = ref(false)
const savingTab = ref(false)
const tabLoading = ref(false)
const teacherRows = ref<EditableTeacher[]>([])
const scopeRows = ref<TeachingScopeItem[]>([])
const studentRows = ref<ClassStudentRow[]>([])
const textbookRows = ref<ClassTextbookRow[]>([])
const loadedTabs = reactive<Record<string, boolean>>({})

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchTeachingClasses({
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
  const [terms, depts, courses, teachers, classes, majors, directions] = await Promise.all([
    fetchOptions('term'),
    fetchOptions('dept'),
    fetchOptions('course'),
    fetchOptions('teacher'),
    fetchOptions('class'),
    fetchOptions('major'),
    fetchOptions('direction')
  ])
  termOptions.value = terms
  deptOptions.value = depts
  courseOptions.value = courses
  teacherOptions.value = teachers
  classOptions.value = classes
  majorOptions.value = majors
  directionOptions.value = directions
  const planPage = await fetchTeachingPlans({ status: 'APPROVED', pageSize: 100 })
  planOptions.value = planPage.records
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
  form.planId = ''
  form.classCode = ''
  form.className = ''
  form.termId = filter.termId || ''
  form.courseId = ''
  form.deptId = ''
  form.classType = 'NORMAL'
  form.credit = ''
  form.totalHours = 0
  form.capacity = 60
  form.mainTeacherId = ''
  form.campus = ''
  form.remark = ''
}

function fillForm(row: TeachingClassRow): void {
  form.planId = row.planId
  form.classCode = row.classCode
  form.className = row.className
  form.termId = row.termId
  form.courseId = row.courseId
  form.deptId = row.deptId
  form.classType = row.classType || 'NORMAL'
  form.credit = row.credit
  form.totalHours = row.totalHours
  form.capacity = row.capacity
  form.mainTeacherId = row.mainTeacherId
  form.campus = row.campus
  form.remark = row.remark
}

function handlePlanChange(planId: string): void {
  const plan = planOptions.value.find((item) => item.id === planId)
  if (!plan) return
  form.termId = plan.termId
  form.courseId = plan.courseId
  form.deptId = plan.deptId
  if (!form.className) form.className = plan.courseName
}

function openCreate(): void {
  editingId.value = ''
  editingRow.value = null
  resetForm()
  activeTab.value = 'basic'
  drawerVisible.value = true
}

async function openDetail(row: TeachingClassRow): Promise<void> {
  editingId.value = row.id
  editingRow.value = row
  activeTab.value = 'basic'
  drawerVisible.value = true
  fillForm(row)
  loadedTabs.basic = true
  try {
    const detail = await fetchTeachingClassDetail(row.id)
    editingRow.value = detail
    fillForm(detail)
  } catch {
    // 详情接口失败时保留列表行内容，仍可编辑基本信息。
  }
}

function handleDrawerClosed(): void {
  editingId.value = ''
  editingRow.value = null
  teacherRows.value = []
  scopeRows.value = []
  studentRows.value = []
  textbookRows.value = []
  activeTab.value = 'basic'
  for (const key of Object.keys(loadedTabs)) delete loadedTabs[key]
}

function handleTabChange(name: string | number): void {
  const tab = String(name)
  if (!editingId.value) return
  if (loadedTabs[tab]) return
  loadedTabs[tab] = true
  void loadTab(tab)
}

async function loadTab(tab: string): Promise<void> {
  const id = editingId.value
  if (!id) return
  tabLoading.value = true
  try {
    if (tab === 'teachers') {
      const teachers = await fetchClassTeachers(id)
      teacherRows.value = teachers.map((item: ClassTeacherRow) => ({
        teacherId: item.teacherId,
        teacherRole: item.teacherRole || 'MAIN',
        teachHours: item.teachHours
      }))
    } else if (tab === 'scopes') {
      const scopes = await fetchClassScopes(id)
      scopeRows.value = scopes.map((item) => ({
        scopeType: item.scopeType,
        refId: item.refId,
        isRequired: item.isRequired,
        refName: item.refName,
        refCode: item.refCode
      }))
    } else if (tab === 'students') {
      studentRows.value = await fetchClassStudents(id)
    } else if (tab === 'textbooks') {
      textbookRows.value = await fetchClassTextbooks(id)
    }
  } finally {
    tabLoading.value = false
  }
}

function buildPayload(): ClassSaveInput | null {
  if (!form.planId || !form.termId || !form.courseId || !form.deptId) {
    ElMessage.warning('请先选择开课计划、学期、课程与开课院系')
    return null
  }
  const payload: ClassSaveInput = {
    planId: form.planId,
    classCode: form.classCode || undefined,
    className: form.className || undefined,
    termId: form.termId,
    courseId: form.courseId,
    deptId: form.deptId,
    classType: form.classType,
    credit: form.credit || undefined,
    totalHours: form.totalHours,
    capacity: form.capacity,
    mainTeacherId: form.mainTeacherId || undefined,
    campus: form.campus || undefined,
    remark: form.remark || undefined
  }
  if (editingRow.value) payload.version = editingRow.value.version
  return payload
}

async function saveBase(): Promise<void> {
  const formEl = formRef.value
  if (!formEl) return
  const valid = await formEl.validate().catch(() => false)
  if (!valid) return
  const payload = buildPayload()
  if (!payload) return
  savingBase.value = true
  try {
    if (editingId.value) {
      await updateTeachingClass(editingId.value, payload)
      ElMessage.success('教学班已更新')
    } else {
      await createTeachingClass(payload)
      ElMessage.success('教学班已创建')
      drawerVisible.value = false
    }
    await load()
  } finally {
    savingBase.value = false
  }
}

async function toggleStatus(row: TeachingClassRow, status: ClassStatus): Promise<void> {
  const action = status === 'CLOSED' ? '停班' : '开班'
  const agreed = await ElMessageBox.confirm(`确认对「${row.className || row.classCode}」执行${action}？`, `${action}确认`, {
    type: 'warning'
  })
    .then(() => true)
    .catch(() => false)
  if (!agreed) return
  await updateTeachingClassStatus(row.id, status)
  ElMessage.success(`已${action}`)
  await load()
}

async function removeClass(row: TeachingClassRow): Promise<void> {
  const agreed = await ElMessageBox.confirm(
    `删除后不可恢复（已有学生或排课时后端会拒绝），确认删除「${row.className || row.classCode}」？`,
    '删除教学班',
    { type: 'warning' }
  )
    .then(() => true)
    .catch(() => false)
  if (!agreed) return
  await deleteTeachingClass(row.id)
  ElMessage.success('已删除')
  await load()
}

function addTeacherRow(): void {
  teacherRows.value.push({ teacherId: '', teacherRole: 'MAIN', teachHours: 0 })
}

async function saveTeachers(): Promise<void> {
  const id = editingId.value
  if (!id) return
  const teachers = teacherRows.value.filter((item) => item.teacherId)
  if (teachers.length === 0) {
    ElMessage.warning('请至少添加一名教师')
    return
  }
  if (!teachers.some((item) => item.teacherRole === 'MAIN')) {
    ElMessage.warning('请至少保留一名主讲教师')
    return
  }
  savingTab.value = true
  try {
    await saveClassTeachers(
      id,
      teachers.map((item) => ({
        teacherId: item.teacherId,
        teacherRole: item.teacherRole,
        teachHours: item.teachHours
      }))
    )
    ElMessage.success('任课教师已保存')
    await load()
  } finally {
    savingTab.value = false
  }
}

async function saveScopes(): Promise<void> {
  const id = editingId.value
  if (!id) return
  const scopes = scopeRows.value.filter((item) => item.refId && item.scopeType)
  if (scopes.length === 0) {
    ElMessage.warning('请至少配置一条开课范围')
    return
  }
  savingTab.value = true
  try {
    await saveClassScopes(
      id,
      scopes.map((item) => ({
        scopeType: item.scopeType,
        refId: item.refId,
        isRequired: item.isRequired
      }))
    )
    ElMessage.success('开课范围已保存')
  } finally {
    savingTab.value = false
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

.mini {
  width: 120px;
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

.basic-form {
  max-width: 560px;
}

.basic-actions,
.tab-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}

.tab-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
  font-size: 12px;
}
</style>