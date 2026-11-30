<template>
  <div class="page-shell" v-loading="loading">
    <div class="page-heading">
      <div>
        <div class="title-row">
          <h2 class="page-title">{{ program.programName || '培养方案' }}</h2>
          <el-tag :type="statusType" effect="light">{{ statusLabel }}</el-tag>
        </div>
        <p class="page-subtitle">
          {{ program.programCode }} · {{ program.majorName }} · {{ program.gradeYear }} 级 · 第
          {{ program.versionNo }} 版
        </p>
      </div>
      <div class="actions">
        <el-button @click="router.push('/admin/plans')">返回列表</el-button>
        <el-button v-if="editable" type="primary" plain :loading="saving" @click="saveBasic">保存信息</el-button>
        <el-button type="success" plain @click="runValidate">校验方案</el-button>
        <el-button v-if="program.status === 'DRAFT'" type="primary" @click="publish">发布方案</el-button>
        <el-button v-if="program.status === 'PUBLISHED'" type="warning" plain @click="archive">归档</el-button>
      </div>
    </div>

    <el-alert
      v-if="!editable"
      class="tip"
      type="info"
      show-icon
      :closable="false"
      title="已发布或已归档方案不可编辑；如需调整，请复制为新版本草稿。"
    />

    <el-card shadow="never" class="panel">
      <el-tabs v-model="tab">
        <el-tab-pane label="基本信息" name="basic">
          <el-form :model="basic" label-width="130px" class="basic-form">
            <el-form-item label="方案名称">
              <el-input v-model="basic.programName" :disabled="!editable" />
            </el-form-item>
            <el-form-item label="总学分">
              <el-input-number v-model="basic.totalCredits" :precision="1" :step="0.5" :min="0" :max="300" :disabled="!editable" />
            </el-form-item>
            <el-form-item label="学制（年）">
              <el-input-number v-model="basic.durationYears" :precision="1" :step="0.5" :min="2" :max="8" :disabled="!editable" />
            </el-form-item>
            <el-form-item label="生效学期">
              <el-input :model-value="program.effectiveTermName || '发布时使用当前学期'" disabled />
            </el-form-item>
            <el-form-item label="备注">
              <el-input v-model="basic.remark" type="textarea" :rows="4" :disabled="!editable" />
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="课程设置" name="courses">
          <div class="tab-toolbar">
            <span class="tab-summary">共 {{ courses.length }} 门，合计 {{ courseCreditTotal }} 学分</span>
            <el-button v-if="editable" type="primary" size="small" @click="openCourseDialog">
              添加课程
            </el-button>
          </div>
          <el-table :data="courses" stripe>
            <el-table-column prop="termNo" label="学期" width="80" />
            <el-table-column prop="courseCode" label="课程号" width="120" />
            <el-table-column prop="courseName" label="课程名称" min-width="180" />
            <el-table-column prop="categoryName" label="课程类别" width="180" />
            <el-table-column prop="credit" label="学分" width="80" />
            <el-table-column prop="totalHours" label="学时" width="80" />
            <el-table-column prop="assessType" label="考核方式" width="100" />
            <el-table-column label="操作" width="100" v-if="editable">
              <template #default="{ row }">
                <el-button link type="danger" @click="removeCourse(row)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="学分要求" name="requirements">
          <div class="tab-toolbar">
            <span class="tab-summary">要求合计 {{ requirementTotal }} 学分，方案总学分 {{ program.totalCredits }} 学分</span>
            <el-button v-if="editable" type="primary" size="small" :loading="savingReq" @click="saveRequirements">
              保存要求
            </el-button>
          </div>
          <el-table :data="requirements" stripe>
            <el-table-column prop="categoryCode" label="类别编码" width="220" />
            <el-table-column prop="categoryName" label="类别名称" min-width="180" />
            <el-table-column label="要求学分" width="160">
              <template #default="{ row }">
                <el-input-number v-model="row.requiredCredits" :precision="1" :step="0.5" :min="0" :disabled="!editable" />
              </template>
            </el-table-column>
            <el-table-column label="其中选修学分" width="160">
              <template #default="{ row }">
                <el-input-number v-model="row.electiveCredits" :precision="1" :step="0.5" :min="0" :disabled="!editable" />
              </template>
            </el-table-column>
            <el-table-column label="备注">
              <template #default="{ row }">
                <el-input v-model="row.remark" :disabled="!editable" />
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="先修关系" name="prerequisites">
          <div class="tab-toolbar">
            <span class="tab-summary">共 {{ prerequisites.length }} 条先修关系</span>
            <el-button v-if="editable" type="primary" size="small" @click="openPrerequisiteDialog">
              添加先修
            </el-button>
          </div>
          <el-table :data="prerequisites" stripe>
            <el-table-column prop="courseCode" label="课程号" width="120" />
            <el-table-column prop="courseName" label="课程" min-width="160" />
            <el-table-column label="先修课程" min-width="180">
              <template #default="{ row }">{{ row.preCourseCode }} {{ row.preCourseName }}</template>
            </el-table-column>
            <el-table-column prop="minScore" label="最低分" width="100" />
            <el-table-column label="操作" width="100" v-if="editable">
              <template #default="{ row }">
                <el-button link type="danger" @click="removePrerequisite(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="学分替代" name="substitutions">
          <el-table :data="substitutions" stripe>
            <el-table-column prop="sourceCategoryName" label="来源类别" min-width="180" />
            <el-table-column prop="targetCategoryName" label="可替代类别" min-width="180" />
            <el-table-column prop="maxCredits" label="最多替代学分" width="130" />
            <el-table-column prop="remark" label="说明" />
          </el-table>
          <el-empty v-if="!substitutions.length" description="暂无课程替代规则" />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="courseVisible" title="添加方案课程" width="620px" destroy-on-close>
      <el-form :model="courseForm" label-width="110px">
        <el-form-item label="课程" required>
          <el-select v-model="courseForm.courseId" filterable class="full" placeholder="请选择课程" @change="onCourseChange">
            <el-option v-for="item in courseOptions" :key="item.id" :label="`${item.code || ''} ${item.name}`" :value="Number(item.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程类别" required>
          <el-select v-model="courseForm.categoryId" class="full" placeholder="请选择类别">
            <el-option v-for="item in categoryOptions" :key="item.id" :label="item.name" :value="Number(item.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="开课学期" required>
          <el-input-number v-model="courseForm.termNo" :min="1" :max="12" class="full" />
        </el-form-item>
        <el-form-item label="学分">
          <el-input-number v-model="courseForm.credit" :precision="1" :step="0.5" :min="0" :max="30" class="full" />
        </el-form-item>
        <el-form-item label="总学时">
          <el-input-number v-model="courseForm.totalHours" :min="0" :max="400" class="full" />
        </el-form-item>
        <el-form-item label="考核方式">
          <el-select v-model="courseForm.assessType" class="full">
            <el-option label="考试" value="EXAM" />
            <el-option label="考查" value="CHECK" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="courseVisible = false">取消</el-button>
        <el-button type="primary" :loading="courseSaving" @click="addCourse">添加</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="prerequisiteVisible" title="添加先修关系" width="620px" destroy-on-close>
      <el-form :model="prerequisiteForm" label-width="120px">
        <el-form-item label="课程" required>
          <el-select v-model="prerequisiteForm.programCourseId" filterable class="full">
            <el-option v-for="item in courses" :key="item.programCourseId" :label="`${item.courseCode} ${item.courseName}`" :value="Number(item.programCourseId)" />
          </el-select>
        </el-form-item>
        <el-form-item label="先修课程" required>
          <el-select v-model="prerequisiteForm.preProgramCourseId" filterable class="full">
            <el-option v-for="item in courses" :key="item.programCourseId" :label="`${item.courseCode} ${item.courseName}`" :value="Number(item.programCourseId)" />
          </el-select>
        </el-form-item>
        <el-form-item label="最低分">
          <el-input-number v-model="prerequisiteForm.minScore" :min="0" :max="100" class="full" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="prerequisiteVisible = false">取消</el-button>
        <el-button type="primary" :loading="prerequisiteSaving" @click="addPrerequisite">添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addProgramCourse,
  addProgramPrerequisite,
  archiveProgram,
  deleteProgramCourse,
  deleteProgramPrerequisite,
  fetchProgramCourses,
  fetchProgramDetail,
  fetchProgramPrerequisites,
  fetchProgramRequirements,
  fetchProgramSubstitutions,
  normalizeProgram,
  publishProgram,
  saveProgramRequirements,
  updateProgram,
  validateProgram,
  type ProgramCourse,
  type ProgramPrerequisite,
  type ProgramRequirement,
  type ProgramSubstitution,
  type ProgramSummary
} from '@/api/plan'
import { fetchBaseDetail, fetchOptions, type BaseOption } from '@/api/base'

const route = useRoute()
const router = useRouter()
const id = String(route.params.id)
const loading = ref(false)
const saving = ref(false)
const savingReq = ref(false)
const tab = ref('basic')
const program = ref<ProgramSummary>(normalizeProgram({}))
const courses = ref<ProgramCourse[]>([])
type RequirementRow = Omit<ProgramRequirement, 'requiredCredits' | 'electiveCredits'> & {
  requiredCredits: number
  electiveCredits: number
}
const requirements = ref<RequirementRow[]>([])
const prerequisites = ref<ProgramPrerequisite[]>([])
const substitutions = ref<ProgramSubstitution[]>([])
const courseOptions = ref<BaseOption[]>([])
const categoryOptions = ref<BaseOption[]>([])
const basic = reactive({ programName: '', totalCredits: 165, durationYears: 4, remark: '' })

const editable = computed(() => program.value.status === 'DRAFT')
const statusLabel = computed(() => {
  if (program.value.status === 'PUBLISHED') return '已发布'
  if (program.value.status === 'ARCHIVED') return '已归档'
  return '草稿'
})
const statusType = computed(() => (program.value.status === 'PUBLISHED' ? 'success' : program.value.status === 'ARCHIVED' ? 'info' : 'warning'))
const courseCreditTotal = computed(() =>
  courses.value.reduce((sum, item) => sum + Number(item.credit || 0), 0).toFixed(1)
)
const requirementTotal = computed(() =>
  requirements.value.reduce((sum, item) => sum + Number(item.requiredCredits || 0), 0).toFixed(1)
)

const courseVisible = ref(false)
const courseSaving = ref(false)
const courseForm = reactive({ courseId: undefined as number | undefined, categoryId: undefined as number | undefined, termNo: 1, credit: 2, totalHours: 32, assessType: 'EXAM' })
const prerequisiteVisible = ref(false)
const prerequisiteSaving = ref(false)
const prerequisiteForm = reactive({ programCourseId: undefined as number | undefined, preProgramCourseId: undefined as number | undefined, minScore: 60 })

async function load() {
  loading.value = true
  try {
    const detail = await fetchProgramDetail(id)
    program.value = normalizeProgram(detail)
    basic.programName = program.value.programName
    basic.totalCredits = Number(program.value.totalCredits || 0)
    basic.durationYears = Number(program.value.durationYears || 4)
    basic.remark = program.value.remark
    const [courseRows, reqRows, preRows, subRows] = await Promise.all([
      fetchProgramCourses(id),
      fetchProgramRequirements(id),
      fetchProgramPrerequisites(id),
      fetchProgramSubstitutions(id)
    ])
    courses.value = courseRows
    requirements.value = reqRows.map((item) => ({
      ...item,
      requiredCredits: Number(item.requiredCredits || 0),
      electiveCredits: Number(item.electiveCredits || 0)
    }))
    prerequisites.value = preRows
    substitutions.value = subRows
  } finally {
    loading.value = false
  }
}

async function saveBasic() {
  saving.value = true
  try {
    await updateProgram(id, {
      programName: basic.programName,
      totalCredits: basic.totalCredits,
      durationYears: basic.durationYears,
      remark: basic.remark
    })
    ElMessage.success('方案信息已保存')
    await load()
  } finally {
    saving.value = false
  }
}

async function runValidate() {
  const result = await validateProgram(id)
  if (result.valid) {
    ElMessage.success('校验通过，可以发布')
    return
  }
  await ElMessageBox.alert(result.errors.join('<br/>'), '方案校验未通过', {
    dangerouslyUseHTMLString: true,
    confirmButtonText: '知道了'
  })
}

async function publish() {
  const result = await validateProgram(id)
  if (!result.valid) {
    await ElMessageBox.alert(result.errors.join('<br/>'), '校验未通过，不能发布', {
      dangerouslyUseHTMLString: true
    })
    return
  }
  await ElMessageBox.confirm('发布后同专业/方向/年级旧版本会自动归档，确认发布？', '发布培养方案', {
    type: 'warning',
    confirmButtonText: '发布'
  })
  await publishProgram(id)
  ElMessage.success('发布成功')
  await load()
}

async function archive() {
  await ElMessageBox.confirm('归档后该方案不再生效，确认归档？', '归档方案', {
    type: 'warning',
    confirmButtonText: '归档'
  })
  await archiveProgram(id)
  ElMessage.success('已归档')
  await load()
}

function openCourseDialog() {
  courseForm.courseId = undefined
  courseForm.categoryId = undefined
  courseForm.termNo = 1
  courseForm.credit = 2
  courseForm.totalHours = 32
  courseForm.assessType = 'EXAM'
  courseVisible.value = true
}

async function onCourseChange(value: number) {
  const course = await fetchBaseDetail('courses', String(value))
  courseForm.credit = Number(course.credit || 2)
  courseForm.totalHours = Number(course.totalHours || 32)
  courseForm.assessType = String(course.assessType || 'EXAM')
  if (!courseForm.categoryId && course.categoryId) courseForm.categoryId = Number(course.categoryId)
}

async function addCourse() {
  if (!courseForm.courseId || !courseForm.categoryId) {
    ElMessage.warning('请选择课程与课程类别')
    return
  }
  courseSaving.value = true
  try {
    await addProgramCourse(id, {
      courseId: Number(courseForm.courseId),
      categoryId: Number(courseForm.categoryId),
      termNo: Number(courseForm.termNo),
      credit: Number(courseForm.credit),
      totalHours: Number(courseForm.totalHours),
      assessType: courseForm.assessType
    })
    ElMessage.success('课程已加入方案')
    courseVisible.value = false
    courses.value = await fetchProgramCourses(id)
  } finally {
    courseSaving.value = false
  }
}

async function removeCourse(row: ProgramCourse) {
  await ElMessageBox.confirm(`确认从方案中移除《${row.courseName}》？`, '移除课程', { type: 'warning' })
  await deleteProgramCourse(id, String(row.programCourseId))
  ElMessage.success('已移除')
  courses.value = await fetchProgramCourses(id)
}

async function saveRequirements() {
  savingReq.value = true
  try {
    await saveProgramRequirements(
      id,
      requirements.value.map((item) => ({
        categoryId: Number(item.categoryId),
        requiredCredits: Number(item.requiredCredits || 0),
        electiveCredits: Number(item.electiveCredits || 0) || undefined,
        remark: item.remark || undefined
      }))
    )
    ElMessage.success('分类学分要求已保存')
    requirements.value = (await fetchProgramRequirements(id)).map((item) => ({
      ...item,
      requiredCredits: Number(item.requiredCredits || 0),
      electiveCredits: Number(item.electiveCredits || 0)
    }))
  } finally {
    savingReq.value = false
  }
}

function openPrerequisiteDialog() {
  prerequisiteForm.programCourseId = undefined
  prerequisiteForm.preProgramCourseId = undefined
  prerequisiteForm.minScore = 60
  prerequisiteVisible.value = true
}

async function addPrerequisite() {
  if (!prerequisiteForm.programCourseId || !prerequisiteForm.preProgramCourseId) {
    ElMessage.warning('请选择课程与先修课程')
    return
  }
  if (prerequisiteForm.programCourseId === prerequisiteForm.preProgramCourseId) {
    ElMessage.warning('课程不能以自身作为先修课')
    return
  }
  prerequisiteSaving.value = true
  try {
    await addProgramPrerequisite(id, {
      programCourseId: Number(prerequisiteForm.programCourseId),
      preProgramCourseId: Number(prerequisiteForm.preProgramCourseId),
      minScore: Number(prerequisiteForm.minScore)
    })
    ElMessage.success('先修关系已添加')
    prerequisiteVisible.value = false
    prerequisites.value = await fetchProgramPrerequisites(id)
  } finally {
    prerequisiteSaving.value = false
  }
}

async function removePrerequisite(row: ProgramPrerequisite) {
  await ElMessageBox.confirm('确认删除该先修关系？', '删除先修关系', { type: 'warning' })
  await deleteProgramPrerequisite(id, String(row.id))
  ElMessage.success('已删除')
  prerequisites.value = await fetchProgramPrerequisites(id)
}

onMounted(async () => {
  courseOptions.value = await fetchOptions('course')
  categoryOptions.value = await fetchOptions('category')
  await load()
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 40px;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.tip {
  margin-top: 16px;
  border-radius: 12px;
}

.panel {
  margin-top: 18px;
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.basic-form {
  max-width: 620px;
  padding: 12px 0;
}

.tab-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.tab-summary {
  color: var(--jwc-muted);
  font-size: 13px;
}

.full {
  width: 100%;
}
</style>