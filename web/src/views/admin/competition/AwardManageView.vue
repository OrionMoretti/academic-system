<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">获奖管理与学分折算</h2>
        <p class="page-subtitle">登记竞赛获奖并审核；审核通过后按学分规则自动折算，未匹配规则的可手动补折算。</p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="openCreate()">
          <el-icon><Plus /></el-icon>
          登记获奖
        </el-button>
      </div>
    </header>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-input
          v-model="filters.keyword"
          class="keyword"
          placeholder="学号 / 姓名 / 奖项 / 证书编号"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="filters.competitionId"
          class="competition-select"
          placeholder="全部竞赛"
          clearable
          filterable
        >
          <el-option
            v-for="item in competitions"
            :key="item.id"
            :label="`${item.competitionName}（${item.competitionCode}）`"
            :value="item.id"
          />
        </el-select>
        <el-select v-model="filters.status" class="filter" placeholder="审核状态" clearable>
          <el-option
            v-for="item in AWARD_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无获奖记录">
        <el-table-column label="竞赛" min-width="200">
          <template #default="{ row }">
            <div class="cell-title">{{ row.competitionName || '-' }}</div>
            <div class="cell-sub">
              {{ competitionTypeStatus(row.competitionType).label }}
              · {{ competitionLevelStatus(row.competitionLevel).label }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="学生" min-width="140">
          <template #default="{ row }">
            <div class="cell-title">{{ row.studentName || '-' }}</div>
            <div class="cell-sub">{{ row.studentNo || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="奖项" width="110">
          <template #default="{ row }">
            <el-tag :type="awardLevelStatus(row.awardLevel).type" effect="light" size="small">
              {{ awardLevelStatus(row.awardLevel).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="awardName" label="奖项名称" min-width="150">
          <template #default="{ row }">{{ row.awardName || '-' }}</template>
        </el-table-column>
        <el-table-column label="获奖日期" width="120">
          <template #default="{ row }">{{ row.awardDate || '-' }}</template>
        </el-table-column>
        <el-table-column prop="certificateNo" label="证书编号" width="150">
          <template #default="{ row }">{{ row.certificateNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="审核状态" width="100">
          <template #default="{ row }">
            <el-tag :type="awardStatusStatus(row.status).type" effect="light" size="small">
              {{ awardStatusStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="学分折算" width="150">
          <template #default="{ row }">
            <el-tag v-if="row.creditGenerated" type="success" effect="light" size="small">
              {{ creditGeneratedLabel(true, row.credit) }}
            </el-tag>
            <el-tag v-else type="info" effect="plain" size="small">未折算</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.status === 'PENDING'"
              link
              type="primary"
              @click="openAudit(row)"
            >
              审核
            </el-button>
            <el-button
              v-if="row.status === 'APPROVED' && !row.creditGenerated"
              link
              type="warning"
              @click="convertCredit(row)"
            >
              补折算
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
      v-model="createVisible"
      title="登记获奖"
      width="640px"
      destroy-on-close
      @closed="resetCreateForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="选择竞赛" prop="competitionId">
          <el-select
            v-model="form.competitionId"
            class="full"
            placeholder="请选择竞赛"
            filterable
            @change="handleCompetitionSelect"
          >
            <el-option
              v-for="item in competitions"
              :key="item.id"
              :label="`${item.competitionName}（${item.competitionCode}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="参赛学生" prop="registrationId">
          <el-select
            v-model="form.registrationId"
            class="full"
            placeholder="请先选择竞赛，再选择审核通过的报名学生"
            :loading="registrationLoading"
            :disabled="!form.competitionId"
            filterable
          >
            <el-option
              v-for="item in approvedRegistrations"
              :key="item.id"
              :label="`${item.studentName}（${item.studentNo}）${item.teamName ? ' - ' + item.teamName : ''}`"
              :value="item.id"
            />
          </el-select>
          <div v-if="form.competitionId && !registrationLoading && approvedRegistrations.length === 0" class="form-tip">
            该竞赛暂无审核通过的报名，请先在「报名审核」中通过学生报名。
          </div>
        </el-form-item>
        <div class="form-grid">
          <el-form-item label="奖项等级" prop="awardLevel">
            <el-select v-model="form.awardLevel" class="full" placeholder="请选择奖项等级">
              <el-option
                v-for="item in AWARD_LEVEL_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="获奖日期" prop="awardDate">
            <el-date-picker
              v-model="form.awardDate"
              class="full"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="请选择获奖日期"
            />
          </el-form-item>
        </div>
        <el-form-item label="奖项名称" prop="awardName">
          <el-input v-model="form.awardName" maxlength="100" placeholder="如 全国大学生数学建模竞赛一等奖" />
        </el-form-item>
        <el-form-item label="证书编号" prop="certificateNo">
          <el-input v-model="form.certificateNo" maxlength="60" placeholder="选填" />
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
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="auditVisible" title="获奖审核" width="540px" destroy-on-close>
      <el-descriptions v-if="auditRow" :column="2" border size="small" class="audit-info">
        <el-descriptions-item label="竞赛" :span="2">
          {{ auditRow.competitionName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="学生">{{ auditRow.studentName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="学号">{{ auditRow.studentNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="奖项等级">
          {{ awardLevelStatus(auditRow.awardLevel).label }}
        </el-descriptions-item>
        <el-descriptions-item label="奖项名称">{{ auditRow.awardName || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="80px">
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.decision">
            <el-radio value="APPROVE">通过并折算学分</el-radio>
            <el-radio value="REJECT">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input
            v-model="auditForm.comment"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            :placeholder="auditForm.decision === 'REJECT' ? '驳回时必须填写原因' : '选填'"
          />
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="审核通过后系统按「竞赛类型 + 级别 + 奖项等级 + 年份」匹配折算规则并生成学分；无匹配规则时仍可通过，可稍后补折算。"
      />
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="auditing" @click="submitAudit">提交审核</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="获奖详情" size="440px">
      <template v-if="detailRow">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="竞赛">{{ detailRow.competitionName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="竞赛级别">
            {{ competitionLevelStatus(detailRow.competitionLevel).label }}
          </el-descriptions-item>
          <el-descriptions-item label="学生">
            {{ detailRow.studentName || '-' }}（{{ detailRow.studentNo || '-' }}）
          </el-descriptions-item>
          <el-descriptions-item label="奖项">
            {{ awardLevelStatus(detailRow.awardLevel).label }} · {{ detailRow.awardName || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="获奖日期">{{ detailRow.awardDate || '-' }}</el-descriptions-item>
          <el-descriptions-item label="证书编号">{{ detailRow.certificateNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="审核状态">
            {{ awardStatusStatus(detailRow.status).label }}
          </el-descriptions-item>
          <el-descriptions-item label="审核人">{{ detailRow.auditByName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ formatDateTime(detailRow.auditTime) }}</el-descriptions-item>
          <el-descriptions-item label="审核意见">{{ detailRow.auditComment || '-' }}</el-descriptions-item>
          <el-descriptions-item label="学分折算">
            {{ creditGeneratedLabel(detailRow.creditGenerated, detailRow.credit) }}
          </el-descriptions-item>
          <el-descriptions-item label="认定类别">{{ detailRow.categoryName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detailRow.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  auditCompetitionAward,
  convertCompetitionAwardCredit,
  createCompetitionAward,
  fetchCompetitionAwardDetail,
  fetchCompetitionAwards,
  fetchCompetitionRegistrations,
  fetchCompetitions
} from '@/api/competitions'
import type {
  AuditDecision,
  AwardRow,
  AwardSaveInput,
  CompetitionRow,
  RegistrationRow
} from '@/api/competitions'
import { formatDateTime } from '@/utils/teachingLabels'
import {
  AWARD_LEVEL_OPTIONS,
  AWARD_STATUS_OPTIONS,
  awardLevelStatus,
  awardStatusStatus,
  competitionLevelStatus,
  competitionTypeStatus,
  creditGeneratedLabel
} from '@/utils/competitionLabels'

defineOptions({ name: 'AwardManageView' })

const loading = ref(false)
const saving = ref(false)
const auditing = ref(false)
const registrationLoading = ref(false)

const rows = ref<AwardRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const filters = reactive({ keyword: '', competitionId: '', status: '' })

const competitions = ref<CompetitionRow[]>([])

const createVisible = ref(false)
const formRef = ref<FormInstance>()
const approvedRegistrations = ref<RegistrationRow[]>([])

const form = reactive<AwardSaveInput>({
  competitionId: '',
  studentId: '',
  registrationId: '',
  awardLevel: 'FIRST',
  awardName: '',
  awardDate: '',
  certificateNo: '',
  remark: ''
})

const rules: FormRules = {
  competitionId: [{ required: true, message: '请选择竞赛', trigger: 'change' }],
  registrationId: [{ required: true, message: '请选择参赛学生', trigger: 'change' }],
  awardLevel: [{ required: true, message: '请选择奖项等级', trigger: 'change' }],
  awardName: [{ required: true, message: '请输入奖项名称', trigger: 'blur' }]
}

const auditVisible = ref(false)
const auditRow = ref<AwardRow | null>(null)
const auditForm = reactive<{ decision: AuditDecision; comment: string }>({
  decision: 'APPROVE',
  comment: ''
})

const detailVisible = ref(false)
const detailRow = ref<AwardRow | null>(null)

async function loadCompetitionOptions() {
  try {
    const data = await fetchCompetitions({ pageNum: 1, pageSize: 200 })
    competitions.value = data.records
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function load() {
  loading.value = true
  try {
    const data = await fetchCompetitionAwards({
      pageNum: page.pageNum,
      pageSize: page.pageSize,
      keyword: filters.keyword || undefined,
      competitionId: filters.competitionId || undefined,
      status: filters.status || undefined
    })
    rows.value = data.records
    page.total = Number(data.total) || 0
    void enrichCredits(data.records)
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.value = false
  }
}

/**
 * 列表接口不返回折算结果，逐个取详情补齐“学分折算”列与“补折算”按钮状态。
 * 失败时保持“未折算”，不影响列表本身。
 */
async function enrichCredits(items: AwardRow[]) {
  await Promise.all(
    items.map(async (row) => {
      if (row.creditGenerated) return
      try {
        const detail = await fetchCompetitionAwardDetail(row.id)
        if (detail.creditGenerated) {
          row.creditGenerated = true
          row.credit = detail.credit
          row.categoryId = detail.categoryId
          row.categoryName = detail.categoryName
        }
      } catch {
        // 忽略单条详情失败，列表仍可操作
      }
    })
  )
}

function handleSearch() {
  page.pageNum = 1
  void load()
}

function handleReset() {
  filters.keyword = ''
  filters.competitionId = ''
  filters.status = ''
  page.pageNum = 1
  void load()
}

function resetCreateForm() {
  formRef.value?.clearValidate()
  Object.assign(form, {
    competitionId: '',
    studentId: '',
    registrationId: '',
    awardLevel: 'FIRST',
    awardName: '',
    awardDate: '',
    certificateNo: '',
    remark: ''
  })
  approvedRegistrations.value = []
}

function openCreate() {
  resetCreateForm()
  createVisible.value = true
}

async function handleCompetitionSelect(competitionId: string) {
  form.registrationId = ''
  form.studentId = ''
  approvedRegistrations.value = []
  if (!competitionId) return
  registrationLoading.value = true
  try {
    const data = await fetchCompetitionRegistrations(competitionId, {
      pageNum: 1,
      pageSize: 200,
      status: 'APPROVED'
    })
    approvedRegistrations.value = data.records
    if (data.records.length === 0) {
      ElMessage.warning('该竞赛暂无审核通过的报名记录')
    }
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    registrationLoading.value = false
  }
}

function syncStudentFromRegistration() {
  const target = approvedRegistrations.value.find((item) => item.id === form.registrationId)
  if (target) {
    form.studentId = target.studentId
    if (!form.awardName) {
      const competition = competitions.value.find((item) => item.id === form.competitionId)
      const levelLabel = AWARD_LEVEL_OPTIONS.find((item) => item.value === form.awardLevel)?.label
      if (competition && levelLabel) form.awardName = `${competition.competitionName}${levelLabel}`
    }
  }
}

async function submitCreate() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  syncStudentFromRegistration()
  if (!form.studentId) {
    ElMessage.warning('请选择参赛学生')
    return
  }
  saving.value = true
  try {
    await createCompetitionAward({
      competitionId: form.competitionId,
      studentId: form.studentId,
      registrationId: form.registrationId || undefined,
      awardLevel: form.awardLevel,
      awardName: form.awardName.trim(),
      awardDate: form.awardDate || undefined,
      certificateNo: form.certificateNo?.trim() || undefined,
      remark: form.remark?.trim() || undefined
    })
    ElMessage.success('获奖记录已登记，待审核')
    createVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    saving.value = false
  }
}

function openAudit(row: AwardRow) {
  auditRow.value = row
  auditForm.decision = 'APPROVE'
  auditForm.comment = ''
  auditVisible.value = true
}

async function submitAudit() {
  if (!auditRow.value) return
  if (auditForm.decision === 'REJECT' && !auditForm.comment.trim()) {
    ElMessage.warning('驳回时请填写审核意见')
    return
  }
  auditing.value = true
  try {
    const result = await auditCompetitionAward(auditRow.value.id, {
      decision: auditForm.decision,
      comment: auditForm.comment.trim() || undefined
    })
    if (auditForm.decision === 'APPROVE') {
      if (result.creditGenerated) {
        ElMessage.success(
          result.credit
            ? `审核通过，已折算 ${result.credit} 学分`
            : '审核通过，该获奖此前已折算过学分'
        )
      } else {
        ElMessage.warning('审核通过，但未匹配到学分折算规则，可在列表中补折算')
      }
    } else {
      ElMessage.success('获奖记录已驳回')
    }
    auditVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    auditing.value = false
  }
}

async function convertCredit(row: AwardRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定对「${row.studentName}」的「${row.awardName}」补折算学分吗？系统将按竞赛类型、级别、奖项等级匹配规则。`,
    '补折算学分',
    { type: 'warning', confirmButtonText: '折算', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    const result = await convertCompetitionAwardCredit(row.id)
    if (result.generated) {
      ElMessage.success(
        result.credit
          ? `折算成功，已认定 ${result.credit} 学分${result.categoryName ? '（' + result.categoryName + '）' : ''}`
          : '该获奖此前已折算过学分，无需重复折算'
      )
    } else {
      ElMessage.warning(result.message || '未匹配到学分折算规则，请先在「学分规则」中维护')
    }
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

function openDetail(row: AwardRow) {
  detailRow.value = row
  detailVisible.value = true
  void fetchCompetitionAwardDetail(row.id)
    .then((detail) => {
      detailRow.value = detail
    })
    .catch(() => {
      // 详情失败时展示列表已有数据
    })
}

onMounted(async () => {
  await Promise.all([loadCompetitionOptions(), load()])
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

.competition-select {
  width: 280px;
}

.filter {
  width: 140px;
}

.cell-title {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  font-size: 12px;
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

.form-tip {
  margin-top: 4px;
  font-size: 12px;
  color: #d9822b;
}

.audit-info {
  margin-bottom: 18px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>