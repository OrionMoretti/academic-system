<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">竞赛管理</h2>
        <p class="page-subtitle">维护学科竞赛项目，发布后学生方可报名；报名截止、竞赛结束后进入成绩认定流程。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="openCreate()">
          <el-icon><Plus /></el-icon>
          新建竞赛
        </el-button>
      </div>
    </header>

    <div class="summary-grid">
      <div class="summary-item">
        <span class="label">竞赛总数</span>
        <span class="value primary">{{ page.total }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页草稿</span>
        <span class="value">{{ summary.draft }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页报名中</span>
        <span class="value success">{{ summary.signing }}</span>
      </div>
      <div class="summary-item">
        <span class="label">本页已结束</span>
        <span class="value muted-value">{{ summary.finished }}</span>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-input
          v-model="filters.keyword"
          class="keyword"
          placeholder="竞赛编号 / 名称 / 主办方"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-select v-model="filters.competitionType" class="filter" placeholder="竞赛类型" clearable>
          <el-option
            v-for="item in COMPETITION_TYPE_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="filters.level" class="filter" placeholder="竞赛级别" clearable>
          <el-option
            v-for="item in COMPETITION_LEVEL_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="filters.status" class="filter" placeholder="状态" clearable>
          <el-option
            v-for="item in COMPETITION_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无竞赛数据">
        <el-table-column prop="competitionCode" label="竞赛编号" width="140" />
        <el-table-column label="竞赛名称" min-width="220">
          <template #default="{ row }">
            <div class="cell-title">{{ row.competitionName }}</div>
            <div v-if="row.organizer" class="cell-sub">主办：{{ row.organizer }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag :type="competitionTypeStatus(row.competitionType).type" effect="light" size="small">
              {{ competitionTypeStatus(row.competitionType).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="级别" width="100">
          <template #default="{ row }">
            <el-tag :type="competitionLevelStatus(row.level).type" effect="plain" size="small">
              {{ competitionLevelStatus(row.level).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报名时间" min-width="200">
          <template #default="{ row }">
            <div class="cell-sub">{{ formatDateTime(row.signStartTime) }}</div>
            <div class="cell-sub">至 {{ formatDateTime(row.signEndTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="竞赛日期" width="120">
          <template #default="{ row }">{{ row.competitionDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag
              :type="competitionStatusStatus(row.status).type"
              effect="light"
              size="small"
            >
              {{ competitionStatusStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="已通过报名" width="100" align="center">
          <template #default="{ row }">{{ row.registrationCount }}</template>
        </el-table-column>
        <el-table-column label="获奖数" width="80" align="center">
          <template #default="{ row }">{{ row.awardCount }}</template>
        </el-table-column>
        <el-table-column label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="goRegistrations(row)">报名名单</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="row.status === 'DRAFT'"
              link
              type="success"
              @click="changeStatus(row, 'publish')"
            >
              发布
            </el-button>
            <el-button
              v-if="row.status === 'PUBLISHED' || row.status === 'SIGNING'"
              link
              type="warning"
              @click="changeStatus(row, 'close')"
            >
              截止
            </el-button>
            <el-button
              v-if="row.status === 'CLOSED'"
              link
              type="info"
              @click="changeStatus(row, 'finish')"
            >
              结束
            </el-button>
            <el-button
              v-if="row.status === 'DRAFT'"
              link
              type="danger"
              @click="removeCompetition(row)"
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
      :title="editingId ? '编辑竞赛' : '新建竞赛'"
      width="680px"
      destroy-on-close
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <div class="form-grid">
          <el-form-item label="竞赛编号" prop="competitionCode">
            <el-input v-model="form.competitionCode" maxlength="30" placeholder="如 CX2025001" />
          </el-form-item>
          <el-form-item label="竞赛名称" prop="competitionName">
            <el-input v-model="form.competitionName" maxlength="100" placeholder="请输入竞赛名称" />
          </el-form-item>
          <el-form-item label="竞赛类型" prop="competitionType">
            <el-select v-model="form.competitionType" class="full" placeholder="请选择竞赛类型">
              <el-option
                v-for="item in COMPETITION_TYPE_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="竞赛级别" prop="level">
            <el-select v-model="form.level" class="full" placeholder="请选择竞赛级别">
              <el-option
                v-for="item in COMPETITION_LEVEL_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="主办方" prop="organizer">
            <el-input v-model="form.organizer" maxlength="100" placeholder="如 教务处 / 数学与统计学院" />
          </el-form-item>
          <el-form-item label="竞赛日期" prop="competitionDate">
            <el-date-picker
              v-model="form.competitionDate"
              class="full"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="请选择竞赛日期"
            />
          </el-form-item>
          <el-form-item label="报名开始" prop="signStartTime">
            <el-date-picker
              v-model="form.signStartTime"
              class="full"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="请选择报名开始时间"
            />
          </el-form-item>
          <el-form-item label="报名结束" prop="signEndTime">
            <el-date-picker
              v-model="form.signEndTime"
              class="full"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              format="YYYY-MM-DD HH:mm"
              placeholder="请选择报名结束时间"
            />
          </el-form-item>
        </div>
        <el-form-item label="竞赛简介" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="简要说明竞赛内容与参赛要求"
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
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  closeCompetition,
  createCompetition,
  deleteCompetition,
  fetchCompetitions,
  finishCompetition,
  publishCompetition,
  updateCompetition
} from '@/api/competitions'
import type { CompetitionRow, CompetitionSaveInput } from '@/api/competitions'
import { formatDateTime } from '@/utils/teachingLabels'
import {
  COMPETITION_LEVEL_OPTIONS,
  COMPETITION_STATUS_OPTIONS,
  COMPETITION_TYPE_OPTIONS,
  competitionLevelStatus,
  competitionStatusStatus,
  competitionTypeStatus
} from '@/utils/competitionLabels'

defineOptions({ name: 'CompetitionManageView' })

const router = useRouter()

const loading = ref(false)
const saving = ref(false)
const rows = ref<CompetitionRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const filters = reactive({ keyword: '', competitionType: '', level: '', status: '' })

const dialogVisible = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()

function createEmptyForm(): CompetitionSaveInput {
  return {
    competitionCode: '',
    competitionName: '',
    competitionType: 'DISCIPLINE',
    level: 'SCHOOL',
    organizer: '',
    signStartTime: '',
    signEndTime: '',
    competitionDate: '',
    description: '',
    remark: ''
  }
}

const form = reactive<CompetitionSaveInput>(createEmptyForm())

const rules: FormRules = {
  competitionCode: [{ required: true, message: '请输入竞赛编号', trigger: 'blur' }],
  competitionName: [{ required: true, message: '请输入竞赛名称', trigger: 'blur' }],
  competitionType: [{ required: true, message: '请选择竞赛类型', trigger: 'change' }],
  level: [{ required: true, message: '请选择竞赛级别', trigger: 'change' }],
  signStartTime: [{ required: true, message: '请选择报名开始时间', trigger: 'change' }],
  signEndTime: [
    { required: true, message: '请选择报名结束时间', trigger: 'change' },
    {
      validator: (_rule, value: string, callback) => {
        if (value && form.signStartTime && value <= form.signStartTime) {
          callback(new Error('报名结束时间必须晚于开始时间'))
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
  signing: rows.value.filter((item) => item.status === 'SIGNING').length,
  finished: rows.value.filter((item) => item.status === 'FINISHED').length
}))

async function load() {
  loading.value = true
  try {
    const data = await fetchCompetitions({
      pageNum: page.pageNum,
      pageSize: page.pageSize,
      keyword: filters.keyword || undefined,
      competitionType: filters.competitionType || undefined,
      level: filters.level || undefined,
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
  filters.competitionType = ''
  filters.level = ''
  filters.status = ''
  page.pageNum = 1
  void load()
}

function openCreate() {
  editingId.value = ''
  Object.assign(form, createEmptyForm())
  dialogVisible.value = true
}

function openEdit(row: CompetitionRow) {
  editingId.value = row.id
  Object.assign(form, {
    competitionCode: row.competitionCode,
    competitionName: row.competitionName,
    competitionType: row.competitionType,
    level: row.level,
    organizer: row.organizer,
    signStartTime: row.signStartTime,
    signEndTime: row.signEndTime,
    competitionDate: row.competitionDate,
    description: row.description,
    remark: row.remark
  })
  dialogVisible.value = true
}

function resetForm() {
  editingId.value = ''
  Object.assign(form, createEmptyForm())
  formRef.value?.clearValidate()
}

function buildPayload(): CompetitionSaveInput {
  const trim = (value?: string) => (value && value.trim() ? value.trim() : undefined)
  return {
    competitionCode: (form.competitionCode || '').trim(),
    competitionName: (form.competitionName || '').trim(),
    competitionType: form.competitionType,
    level: form.level,
    organizer: trim(form.organizer),
    signStartTime: trim(form.signStartTime),
    signEndTime: trim(form.signEndTime),
    competitionDate: trim(form.competitionDate),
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
      await updateCompetition(editingId.value, buildPayload())
      ElMessage.success('竞赛已更新')
    } else {
      await createCompetition(buildPayload())
      ElMessage.success('竞赛已创建，发布后学生可报名')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    saving.value = false
  }
}

async function changeStatus(row: CompetitionRow, action: 'publish' | 'close' | 'finish') {
  const text = {
    publish: { title: '发布竞赛', content: `确定发布「${row.competitionName}」吗？发布后学生即可报名。` },
    close: { title: '截止报名', content: `确定截止「${row.competitionName}」的报名吗？截止后学生不能再报名。` },
    finish: { title: '结束竞赛', content: `确定结束「${row.competitionName}」吗？结束后可登记获奖并折算学分。` }
  }[action]
  const confirmed = await ElMessageBox.confirm(text.content, text.title, {
    type: 'warning',
    confirmButtonText: '确定',
    cancelButtonText: '取消'
  })
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    if (action === 'publish') await publishCompetition(row.id)
    if (action === 'close') await closeCompetition(row.id)
    if (action === 'finish') await finishCompetition(row.id)
    ElMessage.success(text.title + '成功')
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function removeCompetition(row: CompetitionRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定删除「${row.competitionName}」吗？仅草稿状态可删除，删除后不可恢复。`,
    '删除竞赛',
    { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await deleteCompetition(row.id)
    ElMessage.success('竞赛已删除')
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

function goRegistrations(row: CompetitionRow) {
  void router.push({ path: '/admin/competitions/registrations', query: { competitionId: row.id } })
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
</style>