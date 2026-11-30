<template>
  <div class="page-container">
    <header class="page-heading">
      <div>
        <h2 class="page-title">竞赛报名审核</h2>
        <p class="page-subtitle">按竞赛查看学生报名情况，审核通过后学生方可参赛；驳回须填写原因。</p>
      </div>
      <div class="heading-actions">
        <el-button :loading="exporting" :disabled="!selectedCompetitionId" @click="exportCsv">
          <el-icon><Download /></el-icon>
          导出名单
        </el-button>
      </div>
    </header>

    <el-card class="panel" shadow="never">
      <div class="filters">
        <el-select
          v-model="selectedCompetitionId"
          class="competition-select"
          placeholder="请选择竞赛"
          filterable
          @change="handleCompetitionChange"
        >
          <el-option
            v-for="item in competitions"
            :key="item.id"
            :label="`${item.competitionName}（${item.competitionCode}）`"
            :value="item.id"
          >
            <span class="option-name">{{ item.competitionName }}</span>
            <span class="option-meta">{{ item.competitionCode }}</span>
          </el-option>
        </el-select>
        <el-input
          v-model="filters.keyword"
          class="keyword"
          placeholder="学号 / 姓名 / 团队名称"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-select v-model="filters.status" class="filter" placeholder="报名状态" clearable>
          <el-option
            v-for="item in REGISTRATION_STATUS_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button type="primary" :disabled="!selectedCompetitionId" @click="handleSearch">
          查询
        </el-button>
        <el-button :disabled="!selectedCompetitionId" @click="handleReset">重置</el-button>
      </div>

      <template v-if="selectedCompetition">
        <div class="competition-brief">
          <div class="brief-title">
            {{ selectedCompetition.competitionName }}
            <el-tag
              :type="competitionStatusStatus(selectedCompetition.status).type"
              effect="light"
              size="small"
            >
              {{ competitionStatusStatus(selectedCompetition.status).label }}
            </el-tag>
          </div>
          <div class="brief-meta">
            <span>{{ competitionTypeStatus(selectedCompetition.competitionType).label }}</span>
            <span>{{ competitionLevelStatus(selectedCompetition.level).label }}</span>
            <span>报名截止：{{ formatDateTime(selectedCompetition.signEndTime) }}</span>
          </div>
        </div>

        <div class="summary-grid compact">
          <div class="summary-item">
            <span class="label">报名总数</span>
            <span class="value primary">{{ statistics.totalRegistrations }}</span>
          </div>
          <div class="summary-item">
            <span class="label">待审核</span>
            <span class="value warning-text">{{ statistics.pendingRegistrations }}</span>
          </div>
          <div class="summary-item">
            <span class="label">已通过</span>
            <span class="value success">{{ statistics.approvedRegistrations }}</span>
          </div>
          <div class="summary-item">
            <span class="label">已获奖</span>
            <span class="value">{{ statistics.totalAwards }}</span>
          </div>
        </div>

        <el-table v-loading="loading" :data="rows" stripe empty-text="该竞赛暂无报名记录">
          <el-table-column label="学生" min-width="160">
            <template #default="{ row }">
              <div class="cell-title">{{ row.studentName || '-' }}</div>
              <div class="cell-sub">{{ row.studentNo || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="团队" min-width="150">
            <template #default="{ row }">
              <div>{{ row.teamName || '个人参赛' }}</div>
              <el-tag :type="teamRoleStatus(row.teamRole).type" effect="plain" size="small">
                {{ teamRoleStatus(row.teamRole).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="指导教师" width="120">
            <template #default="{ row }">{{ row.advisorTeacherName || '-' }}</template>
          </el-table-column>
          <el-table-column prop="contactPhone" label="联系电话" width="130">
            <template #default="{ row }">{{ row.contactPhone || '-' }}</template>
          </el-table-column>
          <el-table-column label="报名时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.applyTime) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag
                :type="registrationStatusStatus(row.status).type"
                effect="light"
                size="small"
              >
                {{ registrationStatusStatus(row.status).label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="审核意见" min-width="160">
            <template #default="{ row }">
              <span class="cell-sub">{{ row.auditComment || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <!-- 后端仅允许 PENDING 报名审核，已驳回的不能再审 -->
              <el-button
                v-if="row.status === 'PENDING'"
                link
                type="primary"
                @click="openAudit(row)"
              >
                审核
              </el-button>
              <el-button link type="info" @click="showDetail(row)">详情</el-button>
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
      </template>
      <el-empty v-else description="请选择要审核的竞赛" />
    </el-card>

    <el-dialog v-model="auditVisible" title="报名审核" width="520px" destroy-on-close>
      <el-descriptions v-if="auditRow" :column="2" border size="small" class="audit-info">
        <el-descriptions-item label="学生">{{ auditRow.studentName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="学号">{{ auditRow.studentNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="团队">{{ auditRow.teamName || '个人参赛' }}</el-descriptions-item>
        <el-descriptions-item label="角色">
          {{ teamRoleStatus(auditRow.teamRole).label }}
        </el-descriptions-item>
        <el-descriptions-item label="指导教师">
          {{ auditRow.advisorTeacherName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ auditRow.contactPhone || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="80px" class="audit-form">
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.decision">
            <el-radio value="APPROVE">通过</el-radio>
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
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="auditing" @click="submitAudit">提交审核</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="报名详情" size="420px">
      <template v-if="detailRow">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="竞赛名称">
            {{ detailRow.competitionName || selectedCompetition?.competitionName || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="学生">
            {{ detailRow.studentName || '-' }}（{{ detailRow.studentNo || '-' }}）
          </el-descriptions-item>
          <el-descriptions-item label="团队名称">{{ detailRow.teamName || '个人参赛' }}</el-descriptions-item>
          <el-descriptions-item label="团队角色">
            {{ teamRoleStatus(detailRow.teamRole).label }}
          </el-descriptions-item>
          <el-descriptions-item label="指导教师">
            {{ detailRow.advisorTeacherName || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ detailRow.contactPhone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="报名时间">{{ formatDateTime(detailRow.applyTime) }}</el-descriptions-item>
          <el-descriptions-item label="报名状态">
            {{ registrationStatusStatus(detailRow.status).label }}
          </el-descriptions-item>
          <el-descriptions-item label="审核人">{{ detailRow.auditByName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ formatDateTime(detailRow.auditTime) }}</el-descriptions-item>
          <el-descriptions-item label="审核意见">{{ detailRow.auditComment || '-' }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detailRow.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Download } from '@element-plus/icons-vue'
import {
  auditCompetitionRegistration,
  fetchCompetitionRegistrations,
  fetchCompetitionStatistics,
  fetchCompetitions
} from '@/api/competitions'
import type {
  AuditDecision,
  CompetitionRow,
  CompetitionStatistics,
  RegistrationRow
} from '@/api/competitions'
import { formatDateTime } from '@/utils/teachingLabels'
import {
  competitionLevelStatus,
  competitionStatusStatus,
  competitionTypeStatus,
  REGISTRATION_STATUS_OPTIONS,
  registrationStatusStatus,
  teamRoleStatus
} from '@/utils/competitionLabels'
import { exportFilename, saveBlob } from '@/utils/download'

defineOptions({ name: 'RegistrationAuditView' })

const route = useRoute()

const loading = ref(false)
const exporting = ref(false)
const auditing = ref(false)
const competitions = ref<CompetitionRow[]>([])
const selectedCompetitionId = ref('')
const rows = ref<RegistrationRow[]>([])
const page = reactive({ pageNum: 1, pageSize: 20, total: 0 })
const filters = reactive({ keyword: '', status: '' })

const statistics = reactive<CompetitionStatistics>({
  competitionId: '',
  totalRegistrations: 0,
  pendingRegistrations: 0,
  approvedRegistrations: 0,
  rejectedRegistrations: 0,
  canceledRegistrations: 0,
  totalAwards: 0,
  pendingAwards: 0,
  approvedAwards: 0,
  rejectedAwards: 0
})

const auditVisible = ref(false)
const auditRow = ref<RegistrationRow | null>(null)
const auditForm = reactive<{ decision: AuditDecision; comment: string }>({
  decision: 'APPROVE',
  comment: ''
})

const detailVisible = ref(false)
const detailRow = ref<RegistrationRow | null>(null)

const selectedCompetition = computed(
  () => competitions.value.find((item) => item.id === selectedCompetitionId.value) ?? null
)

async function loadCompetitions() {
  try {
    const data = await fetchCompetitions({ pageNum: 1, pageSize: 200 })
    competitions.value = data.records
    const queryId = typeof route.query.competitionId === 'string' ? route.query.competitionId : ''
    if (queryId && competitions.value.some((item) => item.id === queryId)) {
      selectedCompetitionId.value = queryId
    } else if (competitions.value.length > 0) {
      selectedCompetitionId.value = competitions.value[0].id
    }
    if (selectedCompetitionId.value) {
      await Promise.all([load(), loadStatistics()])
    }
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function load() {
  if (!selectedCompetitionId.value) return
  loading.value = true
  try {
    const data = await fetchCompetitionRegistrations(selectedCompetitionId.value, {
      pageNum: page.pageNum,
      pageSize: page.pageSize,
      keyword: filters.keyword || undefined,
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

async function loadStatistics() {
  if (!selectedCompetitionId.value) return
  try {
    const data = await fetchCompetitionStatistics(selectedCompetitionId.value)
    Object.assign(statistics, data)
  } catch {
    // 错误提示由 http 层统一处理
  }
}

async function handleCompetitionChange() {
  page.pageNum = 1
  page.total = 0
  filters.keyword = ''
  filters.status = ''
  rows.value = []
  await Promise.all([load(), loadStatistics()])
}

function handleSearch() {
  page.pageNum = 1
  void load()
}

function handleReset() {
  filters.keyword = ''
  filters.status = ''
  page.pageNum = 1
  void load()
}

function openAudit(row: RegistrationRow) {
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
    await auditCompetitionRegistration(auditRow.value.id, {
      decision: auditForm.decision,
      comment: auditForm.comment.trim() || undefined
    })
    ElMessage.success(auditForm.decision === 'APPROVE' ? '报名已通过' : '报名已驳回')
    auditVisible.value = false
    await Promise.all([load(), loadStatistics()])
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    auditing.value = false
  }
}

function showDetail(row: RegistrationRow) {
  detailRow.value = row
  detailVisible.value = true
}

function csvCell(value: unknown): string {
  const textValue = value === null || value === undefined ? '' : String(value)
  return `"${textValue.replace(/"/g, '""')}"`
}

async function exportCsv() {
  if (!selectedCompetitionId.value) return
  exporting.value = true
  try {
    const all: RegistrationRow[] = []
    let current = 1
    for (;;) {
      const data = await fetchCompetitionRegistrations(selectedCompetitionId.value, {
        pageNum: current,
        pageSize: 200,
        keyword: filters.keyword || undefined,
        status: filters.status || undefined
      })
      all.push(...data.records)
      const total = Number(data.total) || 0
      if (all.length >= total || data.records.length === 0 || current >= 50) break
      current += 1
    }
    const header = [
      '竞赛名称',
      '学号',
      '姓名',
      '团队名称',
      '团队角色',
      '指导教师',
      '联系电话',
      '报名时间',
      '状态',
      '审核意见',
      '备注'
    ]
    const lines = [header.map(csvCell).join(',')]
    for (const item of all) {
      lines.push(
        [
          selectedCompetition.value?.competitionName ?? item.competitionName,
          item.studentNo,
          item.studentName,
          item.teamName,
          teamRoleStatus(item.teamRole).label,
          item.advisorTeacherName,
          item.contactPhone,
          formatDateTime(item.applyTime),
          registrationStatusStatus(item.status).label,
          item.auditComment,
          item.remark
        ]
          .map(csvCell)
          .join(',')
      )
    }
    const blob = new Blob([`\uFEFF${lines.join('\r\n')}`], {
      type: 'text/csv;charset=utf-8'
    })
    saveBlob(blob, exportFilename('竞赛报名名单', 'csv'))
    ElMessage.success(`已导出 ${all.length} 条报名记录`)
  } catch {
    // 错误提示由 http 层统一处理
  } finally {
    exporting.value = false
  }
}

onMounted(() => {
  void loadCompetitions()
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

.competition-select {
  width: 320px;
}

.option-name {
  margin-right: 8px;
}

.option-meta {
  font-size: 12px;
  color: var(--jwc-muted);
}

.keyword {
  width: 220px;
}

.filter {
  width: 140px;
}

.competition-brief {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 12px 16px;
  margin-bottom: 14px;
  border-radius: 12px;
  background: var(--jwc-bg);
}

.brief-title {
  display: flex;
  align-items: center;
  gap: 10px;
  font-weight: 600;
  color: var(--jwc-ink);
}

.brief-meta {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 13px;
  color: var(--jwc-muted);
}

.summary-grid.compact {
  margin-bottom: 16px;
}

.cell-title {
  font-weight: 600;
  color: var(--jwc-ink);
}

.cell-sub {
  font-size: 12px;
  color: var(--jwc-muted);
}

.warning-text {
  color: #c9860b;
}

.muted-value {
  color: var(--jwc-muted);
}

.audit-info {
  margin-bottom: 18px;
}

.audit-form {
  margin-top: 4px;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>