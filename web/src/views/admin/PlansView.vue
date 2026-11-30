<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">培养方案</h2>
        <p class="page-subtitle">按专业、年级与版本管理培养方案，完成课程、学分要求与发布校验。</p>
      </div>
      <el-button type="primary" @click="createVisible = true">
        <el-icon><Plus /></el-icon> 新建方案
      </el-button>
    </div>

    <el-card shadow="never" class="panel">
      <div class="filters">
        <el-input v-model="query.keyword" class="keyword" placeholder="方案编码 / 名称" clearable @keyup.enter="reload" />
        <el-select v-model="query.status" placeholder="状态" clearable class="filter">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已归档" value="ARCHIVED" />
        </el-select>
        <el-select v-model="query.majorId" placeholder="专业" clearable class="filter">
          <el-option v-for="item in majors" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-button type="primary" plain @click="reload">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="programCode" label="方案编码" width="130" />
        <el-table-column prop="programName" label="方案名称" min-width="220" show-overflow-tooltip />
        <el-table-column prop="majorName" label="专业" width="140" />
        <el-table-column prop="gradeYear" label="年级" width="80" />
        <el-table-column prop="versionNo" label="版本" width="70" />
        <el-table-column prop="totalCredits" label="总学分" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" effect="light">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="effectiveTermName" label="生效学期" width="140" />
        <el-table-column label="操作" width="360" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEditor(row)">编辑</el-button>
            <el-button link type="primary" @click="validate(row)">校验</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="success" @click="publish(row)">发布</el-button>
            <el-button v-if="row.status === 'PUBLISHED'" link type="warning" @click="archive(row)">归档</el-button>
            <el-button link type="primary" @click="copy(row)">复制</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="load"
          @size-change="reload"
        />
      </div>
    </el-card>

    <el-dialog v-model="createVisible" title="新建培养方案" width="620px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="专业" prop="majorId">
          <el-select v-model="form.majorId" class="full" filterable placeholder="请选择专业">
            <el-option v-for="item in majors" :key="item.id" :label="item.name" :value="Number(item.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="年级" prop="gradeYear">
          <el-input-number v-model="form.gradeYear" :min="2000" :max="2200" class="full" />
        </el-form-item>
        <el-form-item label="学习形式" prop="studyForm">
          <el-select v-model="form.studyForm" class="full">
            <el-option label="全日制" value="FULL_TIME" />
            <el-option label="非全日制" value="PART_TIME" />
          </el-select>
        </el-form-item>
        <el-form-item label="方案名称">
          <el-input v-model="form.programName" placeholder="留空则按专业名称自动生成" />
        </el-form-item>
        <el-form-item label="总学分">
          <el-input-number v-model="form.totalCredits" :precision="1" :step="0.5" :min="0" :max="300" class="full" />
        </el-form-item>
        <el-form-item label="学制">
          <el-input-number v-model="form.durationYears" :precision="1" :step="0.5" :min="2" :max="8" class="full" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="createPlan">创建草稿</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { fetchOptions, type BaseOption } from '@/api/base'
import {
  archiveProgram,
  copyProgram,
  createProgram,
  deleteProgram,
  fetchPrograms,
  publishProgram,
  validateProgram,
  type ProgramRow,
  type ProgramStatus
} from '@/api/plan'

const router = useRouter()
const rows = ref<ProgramRow[]>([])
const total = ref(0)
const loading = ref(false)
const majors = ref<BaseOption[]>([])
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '', majorId: '' })
const createVisible = ref(false)
const creating = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  majorId: undefined as number | undefined,
  gradeYear: new Date().getFullYear() - 3,
  studyForm: 'FULL_TIME',
  programName: '',
  totalCredits: 165,
  durationYears: 4,
  remark: ''
})

const rules: FormRules = {
  majorId: [{ required: true, message: '请选择专业', trigger: 'change' }],
  gradeYear: [{ required: true, message: '请选择年级', trigger: 'change' }],
  studyForm: [{ required: true, message: '请选择学习形式', trigger: 'change' }]
}

function statusLabel(status?: string) {
  if (status === 'PUBLISHED') return '已发布'
  if (status === 'ARCHIVED') return '已归档'
  return '草稿'
}

function statusType(status?: string): 'success' | 'info' | 'warning' {
  if (status === 'PUBLISHED') return 'success'
  if (status === 'ARCHIVED') return 'info'
  return 'warning'
}

async function load() {
  loading.value = true
  try {
    const page = await fetchPrograms({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      status: query.status || undefined,
      majorId: query.majorId || undefined
    })
    rows.value = page.records
    total.value = Number(page.total || 0)
  } finally {
    loading.value = false
  }
}

function reload() {
  query.pageNum = 1
  load()
}

function resetQuery() {
  query.keyword = ''
  query.status = ''
  query.majorId = ''
  reload()
}

function openEditor(row: ProgramRow) {
  router.push(`/admin/plans/${row.id}`)
}

async function createPlan() {
  if (!formRef.value) return
  await formRef.value.validate()
  creating.value = true
  try {
    const created = await createProgram({
      majorId: Number(form.majorId),
      gradeYear: form.gradeYear,
      studyForm: form.studyForm,
      programName: form.programName || undefined,
      totalCredits: form.totalCredits,
      durationYears: form.durationYears,
      remark: form.remark || undefined
    })
    ElMessage.success('方案草稿已创建')
    createVisible.value = false
    await router.push(`/admin/plans/${String(created.id)}`)
  } finally {
    creating.value = false
  }
}

async function validate(row: ProgramRow) {
  const result = await validateProgram(row.id)
  if (result.valid) {
    ElMessage.success('校验通过，可以发布')
  } else {
    await ElMessageBox.alert(result.errors.join('<br/>'), '方案校验未通过', {
      dangerouslyUseHTMLString: true,
      confirmButtonText: '知道了'
    })
  }
}

async function publish(row: ProgramRow) {
  const check = await validateProgram(row.id)
  if (!check.valid) {
    await ElMessageBox.alert(check.errors.join('<br/>'), '方案校验未通过，不能发布', {
      dangerouslyUseHTMLString: true
    })
    return
  }
  await ElMessageBox.confirm('发布后同专业/方向/年级的旧版本会自动归档，确认发布？', '发布培养方案', {
    type: 'warning',
    confirmButtonText: '发布'
  })
  await publishProgram(row.id)
  ElMessage.success('发布成功')
  await load()
}

async function archive(row: ProgramRow) {
  await ElMessageBox.confirm('归档后该方案不再作为生效版本，历史数据仍保留。确认归档？', '归档方案', {
    type: 'warning',
    confirmButtonText: '归档'
  })
  await archiveProgram(row.id)
  ElMessage.success('已归档')
  await load()
}

async function copy(row: ProgramRow) {
  const copied = await copyProgram(row.id)
  ElMessage.success('已复制为新版本草稿')
  await router.push(`/admin/plans/${String(copied.id)}`)
}

async function remove(row: ProgramRow) {
  await ElMessageBox.confirm('删除草稿方案后不可恢复，确认删除？', '删除方案', {
    type: 'warning',
    confirmButtonText: '删除'
  })
  await deleteProgram(row.id)
  ElMessage.success('已删除')
  await load()
}

onMounted(async () => {
  majors.value = await fetchOptions('major')
  await load()
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 34px;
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
  width: 160px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.full {
  width: 100%;
}
</style>