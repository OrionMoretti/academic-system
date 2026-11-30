<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">竞赛学分规则</h2>
        <p class="page-subtitle">
          按「竞赛类型 + 级别 + 奖项等级 + 生效年份」维护学分折算规则，获奖审核通过后自动生成学分认定。
        </p>
      </div>
      <div class="heading-actions">
        <el-button type="primary" @click="openCreate()">
          <el-icon><Plus /></el-icon>
          新增规则
        </el-button>
      </div>
    </header>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select v-model="filters.competitionType" class="filter" placeholder="竞赛类型" clearable>
          <el-option
            v-for="item in typeOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="filters.status" class="filter" placeholder="状态" clearable>
          <el-option
            v-for="item in CREDIT_RULE_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" @click="handleSearch">查询</el-button>
        <el-button @click="handleReset">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" stripe empty-text="暂无学分规则，请先新增">
        <el-table-column label="竞赛类型" width="120">
          <template #default="{ row }">
            <el-tag :type="competitionTypeStatus(row.competitionType).type" effect="light" size="small">
              {{ competitionTypeStatus(row.competitionType).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="竞赛级别" width="100">
          <template #default="{ row }">
            {{ competitionLevelStatus(row.competitionLevel).label }}
          </template>
        </el-table-column>
        <el-table-column label="奖项等级" width="100">
          <template #default="{ row }">
            <el-tag :type="awardLevelStatus(row.awardLevel).type" effect="plain" size="small">
              {{ awardLevelStatus(row.awardLevel).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="认定类别" width="140">
          <template #default="{ row }">{{ row.categoryName || categoryName(row.categoryId) }}</template>
        </el-table-column>
        <el-table-column label="折算学分" width="100" align="center">
          <template #default="{ row }">
            <span class="credit-value">{{ row.credit || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="effectiveYear" label="生效年份" width="100" align="center" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="creditRuleStatus(row.status).type" effect="light" size="small">
              {{ creditRuleStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160">
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="removeRule(row)">删除</el-button>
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

    <el-card class="panel trial-panel" shadow="never">
      <div class="trial-header">
        <div>
          <h3 class="trial-title">学分试算</h3>
          <p class="trial-subtitle">选择竞赛类型、级别、奖项等级与年份，预览可折算的学分与认定类别。</p>
        </div>
      </div>
      <div class="trial-form">
        <el-select v-model="trial.competitionType" class="trial-field" placeholder="竞赛类型">
          <el-option
            v-for="item in typeOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="trial.competitionLevel" class="trial-field" placeholder="竞赛级别">
          <el-option
            v-for="item in levelOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="trial.awardLevel" class="trial-field" placeholder="奖项等级">
          <el-option
            v-for="item in awardOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-select v-model="trial.year" class="trial-field small" placeholder="年份">
          <el-option
            v-for="item in yearOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" :loading="calculating" @click="runCalculate">试算</el-button>
      </div>

      <div v-if="trialResult" class="trial-result">
        <template v-if="trialResult.matched">
          <div class="result-item">
            <span class="result-label">可折算学分</span>
            <span class="result-value primary">{{ trialResult.credit || '-' }}</span>
          </div>
          <div class="result-item">
            <span class="result-label">认定类别</span>
            <span class="result-value">
              {{ trialResult.categoryName || categoryName(trialResult.categoryId) || '-' }}
            </span>
          </div>
          <div class="result-item">
            <span class="result-label">生效年份</span>
            <span class="result-value">{{ trialResult.effectiveYear || trial.year }}</span>
          </div>
          <div class="result-item wide">
            <span class="result-label">命中规则</span>
            <span class="result-value">
              {{ trialResult.ruleId ? '规则 #' + trialResult.ruleId : '已匹配' }}
              <span v-if="trialResult.remark" class="result-remark">（{{ trialResult.remark }}）</span>
            </span>
          </div>
        </template>
        <el-alert
          v-else
          type="warning"
          :closable="false"
          show-icon
          title="未匹配到折算规则"
          description="请确认该竞赛类型、级别、奖项等级与年份组合已维护启用的规则。"
        />
      </div>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑学分规则' : '新增学分规则'"
      width="620px"
      destroy-on-close
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <div class="form-grid">
          <el-form-item label="竞赛类型" prop="competitionType">
            <el-select v-model="form.competitionType" class="full" placeholder="请选择">
              <el-option
                v-for="item in typeOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="竞赛级别" prop="competitionLevel">
            <el-select v-model="form.competitionLevel" class="full" placeholder="请选择">
              <el-option
                v-for="item in levelOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="奖项等级" prop="awardLevel">
            <el-select v-model="form.awardLevel" class="full" placeholder="请选择">
              <el-option
                v-for="item in awardOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="认定类别" prop="categoryId">
            <el-select
              v-model="form.categoryId"
              class="full"
              placeholder="默认院选课"
              clearable
              filterable
            >
              <el-option
                v-for="item in categories"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="折算学分" prop="credit">
            <el-input v-model="form.credit" placeholder="如 2.0（最多两位小数）" />
          </el-form-item>
          <el-form-item label="生效年份" prop="effectiveYear">
            <el-select v-model="form.effectiveYear" class="full" placeholder="请选择年份">
              <el-option
                v-for="item in yearOptions"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="1">启用</el-radio>
            <el-radio value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="200"
            show-word-limit
            placeholder="选填，如适用竞赛名称或说明"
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
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  calculateCredit,
  createCreditRule,
  deleteCreditRule,
  fetchCreditRuleOptions,
  fetchCreditRules,
  updateCreditRule
} from '@/api/competitions'
import type {
  CreditCalculateResult,
  CreditRuleRow,
  CreditRuleSaveInput
} from '@/api/competitions'
import { fetchOptions } from '@/api/base'
import type { BaseOption } from '@/api/base'
import {
  AWARD_LEVEL_OPTIONS,
  awardLevelStatus,
  COMPETITION_LEVEL_OPTIONS,
  COMPETITION_TYPE_OPTIONS,
  competitionLevelStatus,
  competitionTypeStatus,
  CREDIT_RULE_STATUS_OPTIONS,
  creditRuleStatus,
  effectiveYearOptions
} from '@/utils/competitionLabels'

defineOptions({ name: 'CreditRuleView' })

interface SelectOption {
  value: string
  label: string
}

const loading = ref(false)
const saving = ref(false)
const calculating = ref(false)

const rows = ref<CreditRuleRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const filters = reactive({ competitionType: '', status: '' })

const typeOptions = ref<SelectOption[]>(COMPETITION_TYPE_OPTIONS.map((item) => ({ ...item })))
const levelOptions = ref<SelectOption[]>(COMPETITION_LEVEL_OPTIONS.map((item) => ({ ...item })))
const awardOptions = ref<SelectOption[]>(AWARD_LEVEL_OPTIONS.map((item) => ({ ...item })))
const categories = ref<BaseOption[]>([])
const yearOptions = effectiveYearOptions()

const dialogVisible = ref(false)
const editingId = ref('')
const formRef = ref<FormInstance>()

const currentYear = String(new Date().getFullYear())
const form = reactive<CreditRuleSaveInput>({
  competitionType: 'MATH_MODEL',
  competitionLevel: 'NATIONAL',
  awardLevel: 'FIRST',
  categoryId: '',
  credit: '',
  effectiveYear: currentYear,
  status: '1',
  remark: ''
})

const rules: FormRules = {
  competitionType: [{ required: true, message: '请选择竞赛类型', trigger: 'change' }],
  competitionLevel: [{ required: true, message: '请选择竞赛级别', trigger: 'change' }],
  awardLevel: [{ required: true, message: '请选择奖项等级', trigger: 'change' }],
  credit: [
    { required: true, message: '请输入折算学分', trigger: 'blur' },
    {
      pattern: /^\d+(\.\d{1,2})?$/,
      message: '请输入数字，最多两位小数',
      trigger: 'blur'
    }
  ],
  effectiveYear: [{ required: true, message: '请选择生效年份', trigger: 'change' }]
}

const trial = reactive({
  competitionType: 'MATH_MODEL',
  competitionLevel: 'NATIONAL',
  awardLevel: 'FIRST',
  year: currentYear
})
const trialResult = ref<CreditCalculateResult | null>(null)

const categoryMap = computed(() => {
  const map = new Map<string, string>()
  for (const item of categories.value) map.set(item.id, item.name)
  return map
})

function categoryName(categoryId?: string): string {
  if (!categoryId) return ''
  return categoryMap.value.get(categoryId) ?? ''
}

function mapCodes(codes: string[], fallback: SelectOption[], labelOf: (code: string) => string) {
  if (!codes || codes.length === 0) return fallback.map((item) => ({ ...item }))
  return codes.map((code) => ({ value: code, label: labelOf(code) }))
}

async function loadOptions() {
  try {
    const data = await fetchCreditRuleOptions()
    typeOptions.value = mapCodes(data.competitionTypes, typeOptions.value, (code) =>
      competitionTypeStatus(code).label === '未知' ? code : competitionTypeStatus(code).label
    )
    levelOptions.value = mapCodes(data.competitionLevels, levelOptions.value, (code) =>
      competitionLevelStatus(code).label === '未知' ? code : competitionLevelStatus(code).label
    )
    awardOptions.value = mapCodes(data.awardLevels, awardOptions.value, (code) =>
      awardLevelStatus(code).label === '未知' ? code : awardLevelStatus(code).label
    )
  } catch {
    // 选项接口失败时沿用本地枚举兜底
  }
  try {
    categories.value = await fetchOptions('category')
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function load() {
  loading.value = true
  try {
    const data = await fetchCreditRules({
      pageNum: page.pageNum,
      pageSize: page.pageSize,
      competitionType: filters.competitionType || undefined,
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
  filters.competitionType = ''
  filters.status = ''
  page.pageNum = 1
  void load()
}

function resetForm() {
  editingId.value = ''
  formRef.value?.clearValidate()
  Object.assign(form, {
    competitionType: 'MATH_MODEL',
    competitionLevel: 'NATIONAL',
    awardLevel: 'FIRST',
    categoryId: '',
    credit: '',
    effectiveYear: currentYear,
    status: '1',
    remark: ''
  })
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: CreditRuleRow) {
  editingId.value = row.id
  Object.assign(form, {
    competitionType: row.competitionType,
    competitionLevel: row.competitionLevel,
    awardLevel: row.awardLevel,
    categoryId: row.categoryId,
    credit: row.credit,
    effectiveYear: row.effectiveYear || currentYear,
    status: row.status || '1',
    remark: row.remark
  })
  dialogVisible.value = true
}

function buildPayload(): CreditRuleSaveInput {
  return {
    competitionType: form.competitionType,
    competitionLevel: form.competitionLevel,
    awardLevel: form.awardLevel,
    categoryId: form.categoryId || undefined,
    credit: (form.credit || '').trim(),
    effectiveYear: form.effectiveYear,
    status: form.status,
    remark: form.remark?.trim() || undefined
  }
}

async function submitForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (editingId.value) {
      await updateCreditRule(editingId.value, buildPayload())
      ElMessage.success('规则已更新')
    } else {
      await createCreditRule(buildPayload())
      ElMessage.success('规则已创建')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    saving.value = false
  }
}

async function removeRule(row: CreditRuleRow) {
  const label = `${competitionTypeStatus(row.competitionType).label} / ${competitionLevelStatus(
    row.competitionLevel
  ).label} / ${awardLevelStatus(row.awardLevel).label}`
  const confirmed = await ElMessageBox.confirm(
    `确定删除规则「${label}」（${row.effectiveYear} 年，${row.credit} 学分）吗？`,
    '删除学分规则',
    { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await deleteCreditRule(row.id)
    ElMessage.success('规则已删除')
    await load()
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function runCalculate() {
  calculating.value = true
  try {
    const data = await calculateCredit({
      competitionType: trial.competitionType,
      competitionLevel: trial.competitionLevel,
      awardLevel: trial.awardLevel,
      year: trial.year
    })
    trialResult.value = data
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    calculating.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadOptions(), load()])
})
</script>

<style scoped>
.panel {
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
  box-shadow: var(--jwc-shadow);
}

.trial-panel {
  margin-top: 18px;
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.filter {
  width: 160px;
}

.credit-value {
  font-weight: 600;
  color: var(--jwc-brand-deep);
}

.cell-main {
  font-weight: 600;
}

.trial-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.trial-title {
  margin: 0;
  font-size: 16px;
  color: var(--jwc-ink);
}

.trial-subtitle {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--jwc-muted);
}

.trial-form {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.trial-field {
  width: 160px;
}

.trial-field.small {
  width: 120px;
}

.trial-result {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  margin-top: 18px;
  padding: 16px;
  border-radius: 14px;
  background: var(--jwc-bg);
}

.result-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 120px;
}

.result-item.wide {
  min-width: 220px;
}

.result-label {
  font-size: 12px;
  color: var(--jwc-muted);
}

.result-value {
  font-size: 16px;
  font-weight: 600;
  color: var(--jwc-ink);
}

.result-value.primary {
  color: var(--jwc-brand);
}

.result-remark {
  font-size: 12px;
  font-weight: 400;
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