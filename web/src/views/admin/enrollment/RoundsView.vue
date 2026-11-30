<template>
  <div class="page-shell">
    <div class="page-heading">
      <div>
        <h2 class="page-title">选课轮次</h2>
        <p class="page-subtitle">维护选课轮次、发布与关闭，配置适用范围、开放教学班及容量/预留座位。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="openCreate">新建轮次</el-button>
      </div>
    </div>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="filter.termId" placeholder="学期" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="filter.status" placeholder="状态" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in ROUND_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-select v-model="filter.mode" placeholder="选课模式" clearable class="filter" @change="applyFilters">
          <el-option v-for="item in ROUND_MODE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-input
          v-model="filter.keyword"
          class="keyword"
          placeholder="搜索轮次编码 / 名称"
          clearable
          @keyup.enter="applyFilters"
        />
        <el-button type="primary" plain @click="applyFilters">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="轮次" min-width="190">
          <template #default="{ row }">
            <div class="cell-title">{{ row.roundName || '-' }}</div>
            <div class="cell-sub">{{ row.roundCode }}<span v-if="row.roundType"> · {{ roundTypeLabel(row.roundType) }}</span></div>
          </template>
        </el-table-column>
        <el-table-column label="学期" prop="termName" min-width="140">
          <template #default="{ row }">{{ row.termName || '-' }}</template>
        </el-table-column>
        <el-table-column label="模式" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="roundModeMeta(row.mode).tag" effect="light">{{ roundModeMeta(row.mode).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="选课窗口" min-width="200">
          <template #default="{ row }">
            <div class="cell-sub">{{ row.startTime || '-' }}</div>
            <div class="cell-sub">至 {{ row.endTime || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="抽签时间" min-width="160">
          <template #default="{ row }">{{ row.lotteryTime || '—' }}</template>
        </el-table-column>
        <el-table-column label="开放班/人数" width="140" align="center">
          <template #default="{ row }">
            <div>{{ row.classCount }} 班 / {{ row.selectedCount }} 人</div>
            <el-progress
              :percentage="capacityPercent(row)"
              :stroke-width="6"
              :show-text="false"
              :status="capacityPercent(row) >= 100 ? 'success' : undefined"
            />
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="roundStatusMeta(row.status).tag" effect="light">{{ roundStatusMeta(row.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="320" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="success" @click="handlePublish(row)">发布</el-button>
            <el-button v-if="row.status !== 'DRAFT' && row.status !== 'CLOSED'" link type="warning" @click="handleClose(row)">关闭</el-button>
            <el-button link type="primary" @click="openScopes(row)">范围</el-button>
            <el-button link type="primary" @click="openClasses(row)">开放班</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="handleDelete(row)">删除</el-button>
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

    <!-- 新建 / 编辑草稿 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑选课轮次' : '新建选课轮次'"
      width="720px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="118px" class="round-form">
        <el-form-item label="学期" prop="termId">
          <el-select v-model="form.termId" filterable placeholder="选择学期" class="full">
            <el-option v-for="item in termOptions" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <div class="form-row">
          <el-form-item label="轮次编码" prop="roundCode">
            <el-input v-model="form.roundCode" maxlength="40" placeholder="如 2026-2027-1-XK1" />
          </el-form-item>
          <el-form-item label="轮次名称" prop="roundName">
            <el-input v-model="form.roundName" maxlength="80" placeholder="如 2026 秋季第一轮选课" />
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item label="轮次类型" prop="roundType">
            <el-select v-model="form.roundType" filterable allow-create default-first-option placeholder="选择或输入" class="full">
              <el-option v-for="item in ROUND_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="选课模式" prop="mode">
            <el-select v-model="form.mode" class="full">
              <el-option v-for="item in ROUND_MODE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item label="开始时间" prop="startTime">
            <el-date-picker
              v-model="form.startTime"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="选课开始"
              class="full"
            />
          </el-form-item>
          <el-form-item label="结束时间" prop="endTime">
            <el-date-picker
              v-model="form.endTime"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="选课结束"
              class="full"
            />
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item label="抽签时间" :prop="form.mode === 'LOTTERY' ? 'lotteryTime' : ''">
            <el-date-picker
              v-model="form.lotteryTime"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="抽签轮次必填"
              class="full"
            />
          </el-form-item>
          <el-form-item label="排序号">
            <el-input-number v-model="form.sortNo" :min="0" :max="999" controls-position="right" />
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item label="退选开始">
            <el-date-picker
              v-model="form.withdrawStartTime"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="可留空"
              class="full"
            />
          </el-form-item>
          <el-form-item label="退选截止">
            <el-date-picker
              v-model="form.withdrawEndTime"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="可留空"
              class="full"
            />
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item label="最大学分" prop="maxCredits">
            <el-input v-model="form.maxCredits" maxlength="10" placeholder="如 30.0" class="full" />
          </el-form-item>
          <el-form-item label="最小学分" prop="minCredits">
            <el-input v-model="form.minCredits" maxlength="10" placeholder="如 15.0" class="full" />
          </el-form-item>
        </div>
        <el-form-item label="允许退选">
          <el-switch v-model="form.allowWithdraw" active-text="允许学生提交退选申请" />
        </el-form-item>
        <el-form-item label="适用范围说明">
          <el-input
            v-model="form.scopeDesc"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
            placeholder="面向专业/年级的文字说明，具体范围在“范围”抽屉配置"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRound">保存草稿</el-button>
      </template>
    </el-dialog>

    <!-- 适用范围 -->
    <el-drawer v-model="scopeVisible" title="适用范围" size="640px" destroy-on-close>
      <el-alert
        v-if="!scopeEditable"
        class="drawer-alert"
        type="info"
        :closable="false"
        show-icon
        title="轮次已发布，适用范围为只读；如需调整请先关闭轮次后按教务流程处理。"
      />
      <div class="tab-toolbar">
        <span class="muted">范围决定哪些学生能参与本轮选课，保存时整体替换。</span>
        <el-button v-if="scopeEditable" size="small" @click="addScopeRow">添加范围</el-button>
      </div>
      <el-table :data="scopeRows" size="small" stripe v-loading="scopeLoading">
        <el-table-column label="范围类型" width="150">
          <template #default="{ row }">
            <el-select v-model="row.scopeType" size="small" :disabled="!scopeEditable" class="full">
              <el-option v-for="item in ROUND_SCOPE_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="范围对象" min-width="200">
          <template #default="{ row }">
            <span v-if="row.scopeType === 'ALL'" class="muted">全体学生</span>
            <el-select
              v-else
              v-model="row.refId"
              size="small"
              filterable
              clearable
              :disabled="!scopeEditable"
              placeholder="选择对象"
              class="full"
            >
              <el-option v-for="item in refOptions(row.scopeType)" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="160">
          <template #default="{ row }">
            <el-input v-model="row.remark" size="small" :disabled="!scopeEditable" maxlength="100" placeholder="可选" />
          </template>
        </el-table-column>
        <el-table-column v-if="scopeEditable" label="操作" width="70">
          <template #default="{ $index }">
            <el-button link type="danger" @click="scopeRows.splice($index, 1)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!scopeLoading && scopeRows.length === 0" description="尚未配置适用范围，发布前请至少配置一项" />
      <template v-if="scopeEditable">
        <div class="tab-actions">
          <el-button @click="scopeVisible = false">关闭</el-button>
          <el-button type="primary" :loading="scopeSaving" @click="saveScopes">保存范围</el-button>
        </div>
      </template>
    </el-drawer>

    <!-- 开放教学班 -->
    <el-drawer v-model="classVisible" title="开放教学班 / 容量 / 预留座位" size="900px" destroy-on-close>
      <el-alert
        v-if="!scopeEditable"
        class="drawer-alert"
        type="info"
        :closable="false"
        show-icon
        title="轮次已发布，开放班配置为只读。"
      />
      <div class="tab-toolbar">
        <div class="add-class">
          <el-select
            v-model="addClassId"
            filterable
            clearable
            :disabled="!scopeEditable"
            placeholder="搜索教学班后添加（班号 / 课程）"
            class="add-class-select"
          >
            <el-option
              v-for="item in availableClassOptions"
              :key="item.id"
              :label="`${item.name || item.id}${item.courseName ? ` · ${item.courseName}` : ''}`"
              :value="item.id"
            />
          </el-select>
          <el-button :disabled="!scopeEditable || !addClassId" @click="addClassRow">添加教学班</el-button>
        </div>
        <el-button link type="primary" :disabled="!scopeEditable" @click="loadCandidateClasses">刷新候选</el-button>
      </div>
      <el-table :data="classRows" size="small" stripe v-loading="classLoading">
        <el-table-column label="班号 / 教学班" min-width="190">
          <template #default="{ row }">
            <div class="cell-title">{{ row.classCode || row.classId }}</div>
            <div class="cell-sub">{{ row.courseName || row.className }}</div>
          </template>
        </el-table-column>
        <el-table-column label="教师" min-width="120">
          <template #default="{ row }">{{ row.teacherNames || '—' }}</template>
        </el-table-column>
        <el-table-column label="教学班容量" width="110" align="center">
          <template #default="{ row }">{{ row.capacity || '—' }}</template>
        </el-table-column>
        <el-table-column label="容量上限" width="140" align="center">
          <template #default="{ row }">
            <el-input-number
              v-model="row.capacityLimit"
              size="small"
              :min="0"
              :max="2000"
              :disabled="!scopeEditable"
              controls-position="right"
            />
          </template>
        </el-table-column>
        <el-table-column label="预留座位" width="140" align="center">
          <template #default="{ row }">
            <el-input-number
              v-model="row.reservedSeats"
              size="small"
              :min="0"
              :max="2000"
              :disabled="!scopeEditable"
              controls-position="right"
            />
          </template>
        </el-table-column>
        <el-table-column label="已选" width="80" align="center">
          <template #default="{ row }">{{ row.selectedCount }}</template>
        </el-table-column>
        <el-table-column label="排序" width="110" align="center">
          <template #default="{ row }">
            <el-input-number
              v-model="row.sortNo"
              size="small"
              :min="0"
              :max="999"
              :disabled="!scopeEditable"
              controls-position="right"
            />
          </template>
        </el-table-column>
        <el-table-column v-if="scopeEditable" label="操作" width="70">
          <template #default="{ $index }">
            <el-button link type="danger" @click="classRows.splice($index, 1)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!classLoading && classRows.length === 0" description="尚未开放教学班，发布前请至少添加一个" />
      <div class="muted hint">容量上限为 0 时沿用教学班容量；预留座位只对重修优先轮次生效。</div>
      <template v-if="scopeEditable">
        <div class="tab-actions">
          <el-button @click="classVisible = false">关闭</el-button>
          <el-button type="primary" :loading="classSaving" @click="saveClasses">保存开放班</el-button>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { fetchOptions, type BaseOption } from '@/api/base'
import {
  ROUND_MODE_OPTIONS,
  ROUND_SCOPE_TYPE_OPTIONS,
  ROUND_STATUS_OPTIONS,
  ROUND_TYPE_OPTIONS,
  closeRound,
  createRound,
  deleteRound,
  fetchRoundClasses,
  fetchRoundDetail,
  fetchRounds,
  fetchRoundScopes,
  publishRound,
  roundModeMeta,
  roundStatusMeta,
  saveRoundClasses,
  saveRoundScopes,
  updateRound,
  type RoundClassInput,
  type RoundClassItem,
  type RoundRecord,
  type RoundSaveInput,
  type RoundScopeItem
} from '@/api/enrollment'
import {
  fetchTeachingClassOptions,
  type TeachingClassOption
} from '@/api/teaching'

const loading = ref(false)
const saving = ref(false)
const rows = ref<RoundRecord[]>([])
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref('0')
const termOptions = ref<BaseOption[]>([])
const gradeOptions = ref<BaseOption[]>([])
const majorOptions = ref<BaseOption[]>([])
const directionOptions = ref<BaseOption[]>([])
const classOptions = ref<BaseOption[]>([])

const filter = reactive({ termId: '', status: '', mode: '', keyword: '' })

const dialogVisible = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()
const form = reactive<RoundSaveInput>(emptyForm())

const scopeVisible = ref(false)
const scopeLoading = ref(false)
const scopeSaving = ref(false)
const scopeRound = ref<RoundRecord | null>(null)
const scopeRows = ref<RoundScopeItem[]>([])
const scopeEditable = computed(() => scopeRound.value?.status === 'DRAFT')

const classVisible = ref(false)
const classLoading = ref(false)
const classSaving = ref(false)
const classRound = ref<RoundRecord | null>(null)
const classRows = ref<RoundClassItem[]>([])
const addClassId = ref('')
const candidateClassOptions = ref<TeachingClassOption[]>([])

const roundTypeLabels: Record<string, string> = Object.fromEntries(
  ROUND_TYPE_OPTIONS.map((item) => [item.value, item.label])
)

function emptyForm(): RoundSaveInput {
  return {
    termId: '',
    roundCode: '',
    roundName: '',
    roundType: '',
    mode: 'FIRST_COME',
    scopeDesc: '',
    startTime: '',
    endTime: '',
    lotteryTime: '',
    withdrawStartTime: '',
    withdrawEndTime: '',
    maxCredits: '',
    minCredits: '',
    allowWithdraw: true,
    sortNo: 0
  }
}

function roundTypeLabel(value?: string): string {
  if (!value) return '—'
  return roundTypeLabels[value] ?? value
}

function capacityPercent(row: RoundRecord): number {
  if (!row.totalCapacity) return 0
  return Math.min(100, Math.round((row.selectedCount / row.totalCapacity) * 100))
}

const rules: FormRules = {
  termId: [{ required: true, message: '请选择学期', trigger: 'change' }],
  roundCode: [
    { required: true, message: '请输入轮次编码', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_-]{2,40}$/, message: '编码仅支持字母、数字、下划线与中划线', trigger: 'blur' }
  ],
  roundName: [{ required: true, message: '请输入轮次名称', trigger: 'blur' }],
  roundType: [{ required: true, message: '请选择或输入轮次类型', trigger: 'change' }],
  mode: [{ required: true, message: '请选择选课模式', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [
    { required: true, message: '请选择结束时间', trigger: 'change' },
    {
      validator: (_rule: unknown, value: string, callback: (error?: Error) => void) => {
        if (!value) return callback()
        if (form.startTime && value <= form.startTime) {
          return callback(new Error('结束时间必须晚于开始时间'))
        }
        callback()
      },
      trigger: 'change'
    }
  ],
  lotteryTime: [
    {
      validator: (_rule: unknown, value: string, callback: (error?: Error) => void) => {
        if (form.mode === 'LOTTERY' && !value) return callback(new Error('抽签轮次必须选择抽签时间'))
        callback()
      },
      trigger: 'change'
    }
  ],
  maxCredits: [{ pattern: /^\d{1,3}(\.\d{1,2})?$/, message: '请输入数字，如 30.0', trigger: 'blur' }],
  minCredits: [{ pattern: /^\d{1,3}(\.\d{1,2})?$/, message: '请输入数字，如 15.0', trigger: 'blur' }]
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await fetchRounds({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      termId: filter.termId || undefined,
      status: filter.status || undefined,
      mode: filter.mode || undefined,
      keyword: filter.keyword.trim() || undefined
    })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function loadOptions(): Promise<void> {
  const [terms, grades, majors, directions, classes] = await Promise.all([
    fetchOptions('term'),
    fetchOptions('grade'),
    fetchOptions('major'),
    fetchOptions('direction'),
    fetchOptions('class')
  ])
  termOptions.value = terms
  gradeOptions.value = grades
  majorOptions.value = majors
  directionOptions.value = directions
  classOptions.value = classes
}

function applyFilters(): void {
  pageNum.value = 1
  void load()
}

function resetFilters(): void {
  filter.termId = ''
  filter.status = ''
  filter.mode = ''
  filter.keyword = ''
  applyFilters()
}

function handleSizeChange(): void {
  pageNum.value = 1
  void load()
}

function resetForm(): void {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

function openCreate(): void {
  editingId.value = ''
  resetForm()
  dialogVisible.value = true
}

async function openEdit(row: RoundRecord): Promise<void> {
  editingId.value = row.id
  resetForm()
  try {
    const detail = await fetchRoundDetail(row.id)
    Object.assign(form, {
      termId: detail.termId,
      roundCode: detail.roundCode,
      roundName: detail.roundName,
      roundType: detail.roundType,
      mode: detail.mode || 'FIRST_COME',
      scopeDesc: detail.scopeDesc,
      startTime: detail.startTime,
      endTime: detail.endTime,
      lotteryTime: detail.lotteryTime,
      withdrawStartTime: detail.withdrawStartTime,
      withdrawEndTime: detail.withdrawEndTime,
      maxCredits: detail.maxCredits,
      minCredits: detail.minCredits,
      allowWithdraw: detail.allowWithdraw,
      sortNo: detail.sortNo
    })
    dialogVisible.value = true
  } catch {
    // http.ts 已统一提示错误。
  }
}

async function saveRound(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload: RoundSaveInput = { ...form }
    if (editingId.value) {
      await updateRound(editingId.value, payload)
      ElMessage.success('轮次已保存')
    } else {
      await createRound(payload)
      ElMessage.success('轮次草稿已创建')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function handlePublish(row: RoundRecord): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `发布后轮次时间、范围与开放班将只读，且学生可见。确认发布「${row.roundName}」？`,
      '发布轮次',
      { type: 'warning', confirmButtonText: '发布', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  await publishRound(row.id)
  ElMessage.success('轮次已发布')
  await load()
}

async function handleClose(row: RoundRecord): Promise<void> {
  try {
    await ElMessageBox.confirm(`关闭后学生将无法继续选课，确认关闭「${row.roundName}」？`, '关闭轮次', {
      type: 'warning',
      confirmButtonText: '关闭',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await closeRound(row.id)
  ElMessage.success('轮次已关闭')
  await load()
}

async function handleDelete(row: RoundRecord): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除草稿轮次「${row.roundName}」？删除后不可恢复。`, '删除轮次', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await deleteRound(row.id)
  ElMessage.success('轮次已删除')
  await load()
}

function refOptions(scopeType: string): BaseOption[] {
  if (scopeType === 'GRADE') return gradeOptions.value
  if (scopeType === 'MAJOR') return majorOptions.value
  if (scopeType === 'DIRECTION') return directionOptions.value
  if (scopeType === 'CLASS') return classOptions.value
  return []
}

async function openScopes(row: RoundRecord): Promise<void> {
  scopeRound.value = row
  scopeRows.value = []
  scopeVisible.value = true
  scopeLoading.value = true
  try {
    const scopes = await fetchRoundScopes(row.id)
    scopeRows.value = scopes.map((item) => ({ ...item }))
  } catch {
    scopeRows.value = []
  } finally {
    scopeLoading.value = false
  }
}

function addScopeRow(): void {
  scopeRows.value.push({ id: '', scopeType: 'MAJOR', refId: '', refName: '', remark: '' })
}

async function saveScopes(): Promise<void> {
  if (!scopeRound.value) return
  for (const row of scopeRows.value) {
    if (!row.scopeType) {
      ElMessage.warning('请选择范围类型')
      return
    }
    if (row.scopeType !== 'ALL' && !row.refId) {
      ElMessage.warning('请选择范围对象')
      return
    }
  }
  scopeSaving.value = true
  try {
    await saveRoundScopes(
      scopeRound.value.id,
      scopeRows.value.map((row) => ({
        scopeType: row.scopeType,
        refId: row.scopeType === 'ALL' ? '' : row.refId,
        remark: row.remark
      }))
    )
    ElMessage.success('适用范围内已保存')
    scopeVisible.value = false
    await load()
  } finally {
    scopeSaving.value = false
  }
}

async function loadCandidateClasses(): Promise<void> {
  if (!classRound.value) return
  try {
    candidateClassOptions.value = await fetchTeachingClassOptions(
      classRound.value.termId || undefined,
      undefined
    )
  } catch {
    candidateClassOptions.value = []
  }
}

async function openClasses(row: RoundRecord): Promise<void> {
  classRound.value = row
  classRows.value = []
  addClassId.value = ''
  classVisible.value = true
  classLoading.value = true
  try {
    const [classes] = await Promise.all([fetchRoundClasses(row.id), loadCandidateClasses()])
    classRows.value = classes.map((item) => ({ ...item }))
  } catch {
    classRows.value = []
  } finally {
    classLoading.value = false
  }
}

const availableClassOptions = computed(() => {
  const used = new Set(classRows.value.map((row) => row.classId))
  return candidateClassOptions.value.filter((item) => !used.has(item.id))
})

function addClassRow(): void {
  const option = availableClassOptions.value.find((item) => item.id === addClassId.value)
  if (!option) return
  classRows.value.push({
    id: '',
    classId: option.id,
    classCode: option.code,
    className: option.name,
    courseName: option.courseName,
    courseCode: '',
    credit: '',
    teacherNames: '',
    capacity: 0,
    capacityLimit: 0,
    reservedSeats: 0,
    selectedCount: 0,
    available: 0,
    sortNo: classRows.value.length + 1
  })
  addClassId.value = ''
}

async function saveClasses(): Promise<void> {
  if (!classRound.value) return
  if (classRows.value.length === 0) {
    ElMessage.warning('请至少添加一个开放教学班')
    return
  }
  const payload: RoundClassInput[] = []
  for (const row of classRows.value) {
    if (row.capacityLimit > 0 && row.reservedSeats > row.capacityLimit) {
      ElMessage.warning(`教学班「${row.classCode || row.classId}」预留座位不能大于容量上限`)
      return
    }
    payload.push({
      classId: row.classId,
      capacityLimit: row.capacityLimit,
      reservedSeats: row.reservedSeats,
      sortNo: row.sortNo
    })
  }
  classSaving.value = true
  try {
    await saveRoundClasses(classRound.value.id, payload)
    ElMessage.success('开放教学班已保存')
    classVisible.value = false
    await load()
  } finally {
    classSaving.value = false
  }
}

onMounted(async () => {
  try {
    await loadOptions()
  } catch {
    // 选项加载失败不阻塞列表。
  }
  await load()
})
</script>

<style scoped>
.page-shell {
  padding: 26px 30px 34px;
}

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

.round-form {
  max-width: 640px;
}

.full {
  width: 100%;
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 12px;
}

.drawer-alert {
  margin-bottom: 14px;
}

.tab-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
  font-size: 12px;
}

.add-class {
  display: flex;
  gap: 10px;
  flex: 1;
}

.add-class-select {
  width: 380px;
}

.tab-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}

.hint {
  margin-top: 10px;
}
</style>