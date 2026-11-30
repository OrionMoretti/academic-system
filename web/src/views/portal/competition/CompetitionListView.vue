<template>
  <div class="page page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">竞赛报名</h2>
        <p class="page-subtitle">浏览已发布的学科竞赛并在线报名；报名后可在「我的竞赛」中查看审核进度。</p>
      </div>
      <div class="heading-actions">
        <el-button @click="goMyCompetitions">
          <el-icon><Trophy /></el-icon>
          我的竞赛
        </el-button>
      </div>
    </header>

    <el-card class="section-card my-panel" shadow="never">
      <div class="card-header">
        <div>
          <h3 class="section-title">我的报名</h3>
          <p class="section-subtitle">待审核或已通过的报名可取消；已取消的报名可重新报名。</p>
        </div>
      </div>
      <el-table
        v-if="myRegistrations.length > 0"
        v-loading="myLoading"
        :data="myRegistrations"
        stripe
        size="small"
      >
        <el-table-column label="竞赛" min-width="200">
          <template #default="{ row }">
            <div class="cell-main">{{ row.competitionName || competitionName(row.competitionId) }}</div>
            <div class="cell-sub">
              {{ competitionTypeStatus(row.competitionType).label }} ·
              {{ competitionLevelStatus(row.competitionLevel).label }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="团队" min-width="140">
          <template #default="{ row }">
            {{ row.teamName || '个人参赛' }}
            <el-tag :type="teamRoleStatus(row.teamRole).type" effect="plain" size="small">
              {{ teamRoleStatus(row.teamRole).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报名时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="registrationStatusStatus(row.status).type" effect="light" size="small">
              {{ registrationStatusStatus(row.status).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="审核意见" min-width="160">
          <template #default="{ row }">
            <span class="cell-sub">{{ row.auditComment || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PENDING' || row.status === 'APPROVED'"
              link
              type="danger"
              @click="cancelRegistration(row)"
            >
              取消报名
            </el-button>
            <span v-else class="cell-sub">—</span>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else-if="!myLoading" description="还没有报名记录，从下方选择竞赛报名吧" />
    </el-card>

    <el-card class="section-card" shadow="never">
      <div class="card-header">
        <div>
          <h3 class="section-title">可报名竞赛</h3>
          <p class="section-subtitle">按报名截止时间排序，报名前请确认竞赛信息与参赛要求。</p>
        </div>
      </div>

      <div class="filters">
        <el-input
          v-model="filters.keyword"
          class="keyword"
          placeholder="搜索竞赛名称 / 编号 / 主办方"
          clearable
          @keyup.enter="loadCompetitions"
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
        <el-button type="primary" :loading="loading" @click="loadCompetitions">查询</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>

      <div v-loading="loading" class="competition-grid">
        <el-card v-for="item in competitions" :key="item.id" class="competition-card" shadow="hover">
          <div class="card-top">
            <div class="card-title">{{ item.competitionName }}</div>
            <el-tag :type="competitionStatusStatus(item.status).type" effect="light" size="small">
              {{ competitionStatusStatus(item.status).label }}
            </el-tag>
          </div>
          <div class="card-tags">
            <el-tag :type="competitionTypeStatus(item.competitionType).type" effect="plain" size="small">
              {{ competitionTypeStatus(item.competitionType).label }}
            </el-tag>
            <el-tag :type="competitionLevelStatus(item.level).type" effect="plain" size="small">
              {{ competitionLevelStatus(item.level).label }}
            </el-tag>
            <span class="card-code">{{ item.competitionCode }}</span>
          </div>
          <p v-if="item.description" class="card-desc">{{ item.description }}</p>
          <div class="card-meta">
            <span v-if="item.organizer">主办：{{ item.organizer }}</span>
            <span>报名截止：{{ formatDateTime(item.signEndTime) }}</span>
            <span v-if="item.competitionDate">竞赛日期：{{ item.competitionDate }}</span>
          </div>
          <div class="card-footer">
            <template v-if="activeRegistration(item.id)">
              <el-tag type="success" effect="light" size="small">已报名</el-tag>
              <el-button link type="danger" @click="cancelRegistration(activeRegistration(item.id)!)">
                取消报名
              </el-button>
            </template>
            <template v-else>
              <el-button
                type="primary"
                size="small"
                :disabled="!canSign(item)"
                @click="openRegistration(item)"
              >
                {{ canSign(item) ? '立即报名' : '不可报名' }}
              </el-button>
            </template>
          </div>
        </el-card>
        <el-empty v-if="!loading && competitions.length === 0" description="暂无可报名竞赛" />
      </div>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      title="竞赛报名"
      width="560px"
      destroy-on-close
      @closed="resetForm"
    >
      <el-alert
        v-if="currentCompetition"
        type="info"
        :closable="false"
        show-icon
        class="reg-alert"
        :title="`${currentCompetition.competitionName}（${currentCompetition.competitionCode}）`"
        :description="`报名截止：${formatDateTime(currentCompetition.signEndTime)}`"
      />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="参赛形式" prop="teamRole">
          <el-radio-group v-model="form.teamRole">
            <el-radio
              v-for="item in TEAM_ROLE_OPTIONS"
              :key="item.value"
              :value="item.value"
            >
              {{ item.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="团队名称" prop="teamName">
          <el-input
            v-model="form.teamName"
            maxlength="60"
            :disabled="form.teamRole === 'INDIVIDUAL'"
            placeholder="个人参赛可不填"
          />
        </el-form-item>
        <el-form-item label="指导教师" prop="advisorTeacherId">
          <el-select
            v-model="form.advisorTeacherId"
            class="full"
            placeholder="选填，请选择指导教师"
            clearable
            filterable
          >
            <el-option
              v-for="item in teachers"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="联系电话" prop="contactPhone">
          <el-input v-model="form.contactPhone" maxlength="20" placeholder="便于竞赛负责人联系" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="200"
            show-word-limit
            placeholder="选填，如队伍成员说明"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitRegistration">
          提交报名
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Trophy } from '@element-plus/icons-vue'
import {
  cancelCompetitionRegistration,
  createCompetitionRegistration,
  fetchCompetitionEligible,
  fetchCompetitions,
  fetchMyRegistrations
} from '@/api/competitions'
import type { CompetitionRow, RegistrationRow } from '@/api/competitions'
import { fetchOptions } from '@/api/base'
import type { BaseOption } from '@/api/base'
import { formatDateTime } from '@/utils/teachingLabels'
import {
  COMPETITION_LEVEL_OPTIONS,
  COMPETITION_TYPE_OPTIONS,
  competitionLevelStatus,
  competitionStatusStatus,
  competitionTypeStatus,
  registrationStatusStatus,
  TEAM_ROLE_OPTIONS,
  teamRoleStatus
} from '@/utils/competitionLabels'

defineOptions({ name: 'CompetitionListView' })

const router = useRouter()

const loading = ref(false)
const myLoading = ref(false)
const submitting = ref(false)

const competitions = ref<CompetitionRow[]>([])
const myRegistrations = ref<RegistrationRow[]>([])
const teachers = ref<BaseOption[]>([])
const filters = reactive({ keyword: '', competitionType: '', level: '' })

const dialogVisible = ref(false)
const currentCompetition = ref<CompetitionRow | null>(null)
const formRef = ref<FormInstance>()
const form = reactive({
  teamName: '',
  teamRole: 'INDIVIDUAL',
  advisorTeacherId: '',
  contactPhone: '',
  remark: ''
})

const rules: FormRules = {
  teamRole: [{ required: true, message: '请选择参赛形式', trigger: 'change' }],
  contactPhone: [
    {
      pattern: /^1[3-9]\d{9}$/,
      message: '请输入正确的手机号',
      trigger: 'blur'
    }
  ]
}

function activeRegistration(competitionId: string): RegistrationRow | undefined {
  return myRegistrations.value.find(
    (item) =>
      item.competitionId === competitionId &&
      (item.status === 'PENDING' || item.status === 'APPROVED')
  )
}

function competitionName(competitionId: string): string {
  return competitions.value.find((item) => item.id === competitionId)?.competitionName ?? '-'
}

function canSign(item: CompetitionRow): boolean {
  return item.status === 'PUBLISHED' || item.status === 'SIGNING'
}

async function loadCompetitions() {
  loading.value = true
  try {
    const data = await fetchCompetitions({
      pageNum: 1,
      pageSize: 100,
      keyword: filters.keyword || undefined,
      competitionType: filters.competitionType || undefined,
      level: filters.level || undefined
    })
    competitions.value = data.records.filter(
      (item) => item.status === 'PUBLISHED' || item.status === 'SIGNING' || item.status === 'CLOSED'
    )
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    loading.value = false
  }
}

async function loadMyRegistrations() {
  myLoading.value = true
  try {
    myRegistrations.value = await fetchMyRegistrations()
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    myLoading.value = false
  }
}

function resetFilters() {
  filters.keyword = ''
  filters.competitionType = ''
  filters.level = ''
  void loadCompetitions()
}

async function openRegistration(item: CompetitionRow) {
  currentCompetition.value = item
  resetForm()
  dialogVisible.value = true
  try {
    const eligible = await fetchCompetitionEligible(item.id)
    if (!eligible.eligible) {
      dialogVisible.value = false
      ElMessage.warning(eligible.reason || '当前不在报名时间内，暂不可报名')
      return
    }
    // 后端允许“已取消”的报名重新提交，因此只拦截仍在流程中的报名
    if (activeRegistration(item.id)) {
      dialogVisible.value = false
      ElMessage.info('你已报名该竞赛')
      await loadMyRegistrations()
    }
  } catch {
    // 预检接口失败时仍允许提交，最终以后端校验为准
  }
}

function resetForm() {
  formRef.value?.clearValidate()
  form.teamName = ''
  form.teamRole = 'INDIVIDUAL'
  form.advisorTeacherId = ''
  form.contactPhone = ''
  form.remark = ''
}

async function submitRegistration() {
  if (!currentCompetition.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await createCompetitionRegistration(currentCompetition.value.id, {
      teamName: form.teamName.trim() || undefined,
      teamRole: form.teamRole,
      advisorTeacherId: form.advisorTeacherId || undefined,
      contactPhone: form.contactPhone.trim() || undefined,
      remark: form.remark.trim() || undefined
    })
    ElMessage.success('报名已提交，请等待审核')
    dialogVisible.value = false
    await Promise.all([loadCompetitions(), loadMyRegistrations()])
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    submitting.value = false
  }
}

async function cancelRegistration(row: RegistrationRow) {
  const confirmed = await ElMessageBox.confirm(
    `确定取消「${row.competitionName || competitionName(row.competitionId)}」的报名吗？`,
    '取消报名',
    { type: 'warning', confirmButtonText: '取消报名', cancelButtonText: '再想想' }
  )
    .then(() => true)
    .catch(() => false)
  if (!confirmed) return

  try {
    await cancelCompetitionRegistration(row.id)
    ElMessage.success('报名已取消')
    await Promise.all([loadCompetitions(), loadMyRegistrations()])
  } catch {
    // 错误提示由 http 层统一处理
  }
}

function goMyCompetitions() {
  void router.push('/portal/competitions/my')
}

onMounted(async () => {
  await Promise.all([loadCompetitions(), loadMyRegistrations()])
  fetchOptions('teacher')
    .then((data) => {
      teachers.value = data
    })
    .catch(() => {
      // 教师下拉失败不影响报名主流程
    })
})
</script>

<style scoped>
.page {
  padding-bottom: 40px;
}

.my-panel {
  margin-bottom: 20px;
}

.section-title {
  margin: 0;
  font-size: 16px;
  color: var(--jwc-ink);
}

.section-subtitle {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--jwc-muted);
}

.filters {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin: 16px 0;
}

.keyword {
  width: 260px;
}

.filter {
  width: 150px;
}

.competition-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 16px;
  min-height: 120px;
}

.competition-card {
  border: 1px solid var(--jwc-border);
  border-radius: var(--jwc-radius);
}

.competition-card :deep(.el-card__body) {
  display: flex;
  flex-direction: column;
  gap: 10px;
  height: 100%;
}

.card-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.card-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--jwc-ink);
  line-height: 1.4;
}

.card-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.card-code {
  font-size: 12px;
  color: var(--jwc-muted);
}

.card-desc {
  margin: 0;
  font-size: 13px;
  color: var(--jwc-text);
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.card-meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: var(--jwc-muted);
}

.card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: auto;
  padding-top: 8px;
  border-top: 1px dashed var(--jwc-border);
}

.cell-main {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.reg-alert {
  margin-bottom: 16px;
}

.full {
  width: 100%;
}
</style>